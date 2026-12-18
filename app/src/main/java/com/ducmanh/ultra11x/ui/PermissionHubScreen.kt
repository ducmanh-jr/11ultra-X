package com.ducmanh.ultra11x.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.permissions.PermissionNavigator

@Composable
fun PermissionHubScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config by RearHubRepository.config.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val hasPostNotif = remember(refreshTick) {
        PermissionNavigator.hasPostNotificationPermission(context)
    }
    val canInstallUnknown = remember(refreshTick) {
        PermissionNavigator.canRequestPackageInstalls(context)
    }
    val hasMiSubscreen = remember(refreshTick) {
        PermissionNavigator.isMiSubscreenInstalled(context)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Quyền & Thiết lập HyperOS",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Bấm vào nút từng mục để mở thẳng trang Cài đặt tương ứng trên HyperOS.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF64748B)
            )
        }

        item {
            AutoStatusCard(
                title = "1. Quyền hiện thông báo",
                description = "Cho phép hiển thị trạng thái hoặc thông báo cập nhật.",
                granted = hasPostNotif,
                buttonLabel = "Cấp quyền ngay",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        }

        item {
            AutoStatusCard(
                title = "2. Cài đặt bản cập nhật từ GitHub (OTA)",
                description = "Cho phép 11ultra-X tự mở trình cài đặt APK khi có phiên bản mới trên GitHub.",
                granted = canInstallUnknown,
                buttonLabel = "Cho phép cài đặt ứng dụng",
                onClick = { PermissionNavigator.openUnknownAppSources(context) }
            )
        }

        item {
            ManualCheckCard(
                title = "3. HyperOS: Tự khởi chạy (Autostart)",
                description = "Mở trình bảo mật Xiaomi để cho phép 11ultra-X tự khởi chạy.",
                buttonLabel = "Mở Autostart Xiaomi",
                checked = config.manualAutostartAck,
                onCheckedChange = { ack ->
                    RearHubRepository.updateConfig { it.copy(manualAutostartAck = ack) }
                },
                onActionClick = { PermissionNavigator.openXiaomiAutostart(context) }
            )
        }

        item {
            ManualCheckCard(
                title = "4. HyperOS: Quyền khác (Pop-up & Màn hình khóa)",
                description = "Cho phép hiển thị pop-up chạy nền và trên màn hình khóa.",
                buttonLabel = "Mở Quyền khác Xiaomi",
                checked = config.manualOtherPermAck,
                onCheckedChange = { ack ->
                    RearHubRepository.updateConfig { it.copy(manualOtherPermAck = ack) }
                },
                onActionClick = { PermissionNavigator.openXiaomiOtherPermissions(context) }
            )
        }

        item {
            OutlinedCard(
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF0F9FF)),
                border = BorderStroke(1.dp, Color(0xFFBAE6FD))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Màn hình phụ gốc (com.xiaomi.misubscreenui)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0369A1)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (hasMiSubscreen) {
                            "Đã tìm thấy gói hệ thống com.xiaomi.misubscreenui. Bấm bên dưới để mở nhanh cài đặt gốc."
                        } else {
                            "Không phát hiện com.xiaomi.misubscreenui."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF334155)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { PermissionNavigator.openMiSubscreenSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở cài đặt Màn hình phụ Xiaomi")
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoStatusCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (granted) "✓ Đã bật" else "Chưa bật",
                    color = if (granted) Color(0xFF16A34A) else Color(0xFFDC2626),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
            Spacer(Modifier.height(10.dp))
            if (granted) {
                OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Mở lại cài đặt")
                }
            } else {
                Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun ManualCheckCard(
    title: String,
    description: String,
    buttonLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onActionClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Spacer(Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onActionClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(buttonLabel)
                }
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                Text("Xong", style = MaterialTheme.typography.labelMedium, color = Color(0xFF334155))
            }
        }
    }
}
