package com.ducmanh.ultra11x.ui

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ducmanh.ultra11x.data.InstalledAppInfo
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizationScreen() {
    val context = LocalContext.current
    val config by RearHubRepository.config.collectAsState()
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            apps.filter {
                it.packageName != context.packageName &&
                    pm.getLaunchIntentForPackage(it.packageName) != null
            }
                .map {
                    InstalledAppInfo(
                        packageName = it.packageName,
                        label = pm.getApplicationLabel(it).toString()
                    )
                }
                .sortedBy { it.label.lowercase() }
        }
    }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Hiển thị & Thời gian chờ",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tự tắt màn hình phụ sau:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                    Spacer(Modifier.height(6.dp))
                    val timeouts = listOf(15 to "15s", 30 to "30s", 60 to "60s", 120 to "2p", 0 to "Luôn sáng")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        timeouts.forEach { (sec, label) ->
                            FilterChip(
                                selected = config.timeoutSeconds == sec,
                                onClick = {
                                    RearHubRepository.updateConfig { it.copy(timeoutSeconds = sec) }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = config.customAodTagline,
                        onValueChange = { text ->
                            RearHubRepository.updateConfig { it.copy(customAodTagline = text.take(24)) }
                        },
                        label = { Text("Dòng chữ hiển thị") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Màu điểm nhấn:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                    Spacer(Modifier.height(6.dp))
                    val colors = listOf(0xFF0284C7L, 0xFF059669L, 0xFFDB2777L, 0xFFD97706L, 0xFF7C3AEDL)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colors.forEach { hex ->
                            val selected = config.accentColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        RearHubRepository.updateConfig { it.copy(accentColorHex = hex) }
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Xoay ngang 90° (294 × 126)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.landscapeMode,
                            onCheckedChange = { v ->
                                RearHubRepository.updateConfig { it.copy(landscapeMode = v) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chống lưu ảnh OLED (Pixel Shift)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.burnInProtection,
                            onCheckedChange = { v ->
                                RearHubRepository.updateConfig { it.copy(burnInProtection = v) }
                            }
                        )
                    }
                }
            }
        }

        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Bộ lọc App thông báo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cho phép tất cả ứng dụng", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.allowAllNotificationApps,
                            onCheckedChange = { v ->
                                RearHubRepository.updateConfig { it.copy(allowAllNotificationApps = v) }
                            }
                        )
                    }
                    if (!config.allowAllNotificationApps) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Tìm ứng dụng...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (!config.allowAllNotificationApps) {
            items(filteredApps, key = { it.packageName }) { app ->
                val checked = app.packageName in config.allowedPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            RearHubRepository.updateConfig { cfg ->
                                val next = cfg.allowedPackages.toMutableSet()
                                if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                cfg.copy(allowedPackages = next)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            RearHubRepository.updateConfig { cfg ->
                                val next = cfg.allowedPackages.toMutableSet()
                                if (isChecked) next.add(app.packageName) else next.remove(app.packageName)
                                cfg.copy(allowedPackages = next)
                            }
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF0F172A))
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}
