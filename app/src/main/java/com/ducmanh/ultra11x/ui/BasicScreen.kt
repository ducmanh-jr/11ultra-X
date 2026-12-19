package com.ducmanh.ultra11x.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.ui.components.PillSelector
import com.ducmanh.ultra11x.ui.components.SettingNavRow
import com.ducmanh.ultra11x.ui.components.SettingsSection
import com.ducmanh.ultra11x.ui.components.formatSystemTimeoutMs

@Composable
fun BasicScreen(
    onWakeRearNow: () -> Unit,
    onSelectTimeout: (Int) -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by RearHubRepository.config.collectAsState()
    val displays by RearHubRepository.displays.collectAsState()
    val systemTimeoutMs by RearHubRepository.systemTimeoutMs.collectAsState()
    val statusLog by RearHubRepository.statusLog.collectAsState()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                RearDisplayEngine.refreshStatus(probeRoot = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val rearDisplay = remember(displays) {
        displays.firstOrNull { !it.isDefault }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Sáng ngay (Wake Rear Display)
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.LightMode,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Màn hình phụ Mi 11 Ultra",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (rearDisplay != null) {
                            "● Đã thấy màn phụ: ID=${rearDisplay.displayId} (${rearDisplay.widthPx}×${rearDisplay.heightPx}) • ${rearDisplay.stateName}"
                        } else {
                            "○ Chưa phát hiện màn hình phụ (displayId ≠ 0)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            rearDisplay == null -> Color(0xFF64748B)
                            rearDisplay.stateName == "ON" -> Color(0xFF16A34A)
                            else -> Color(0xFFD97706)
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = statusLog,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onWakeRearNow,
                            modifier = Modifier.weight(1.3f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Sáng ngay")
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Quét lại")
                        }
                    }
                }
            }
        }

        // 2. Đổi thời gian sáng 30s mặc định -> 60s / 120s
        item {
            SettingsSection(title = "THỜI GIAN SÁNG MÀN HÌNH PHỤ") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mặc định Xiaomi là 30 giây. Chọn 60s hoặc 120s để màn phụ sáng lâu hơn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = systemTimeoutMs?.let {
                        "Hệ thống hiện tại: ${formatSystemTimeoutMs(it)}"
                    } ?: "Hệ thống hiện tại: chưa đọc được (mặc định 30s)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0284C7)
                )
                Spacer(Modifier.height(12.dp))
                PillSelector(
                    options = listOf(
                        30 to "30s (gốc)",
                        60 to "60s",
                        120 to "120s"
                    ),
                    selected = config.timeoutSeconds,
                    onSelect = onSelectTimeout
                )
                Spacer(Modifier.height(8.dp))
                PillSelector(
                    options = listOf(
                        300 to "5 phút",
                        0 to "Luôn sáng"
                    ),
                    selected = config.timeoutSeconds,
                    onSelect = onSelectTimeout
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Mức thời gian đã đổi sẽ lưu thẳng vào hệ thống, không mất khi khởi động lại máy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B)
                )
            }
        }

        // 3. Mở nhanh màn hình phụ gốc Xiaomi
        item {
            SettingsSection(title = "TIỆN ÍCH GỐC XIAOMI") {
                SettingNavRow(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = "Mở cài đặt Màn hình phụ Xiaomi",
                    value = "Đồng hồ / GIF",
                    onClick = { PermissionNavigator.openMiSubscreenSettings(context) }
                )
            }
        }
    }
}
