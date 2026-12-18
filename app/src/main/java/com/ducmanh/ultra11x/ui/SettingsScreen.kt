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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.ducmanh.ultra11x.data.AppWakeMode
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import com.ducmanh.ultra11x.ui.components.PillSelector
import com.ducmanh.ultra11x.ui.components.SettingNavRow
import com.ducmanh.ultra11x.ui.components.SettingSwitchRow
import com.ducmanh.ultra11x.ui.components.SettingsDivider
import com.ducmanh.ultra11x.ui.components.SettingsSection

@Composable
fun SettingsScreen(
    onWakeRearNow: () -> Unit,
    onSelectTimeout: (Int) -> Unit,
    onRefresh: () -> Unit,
    onTestAppIcon: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by RearHubRepository.config.collectAsState()
    val displays by RearHubRepository.displays.collectAsState()
    val systemTimeoutMs by RearHubRepository.systemTimeoutMs.collectAsState()
    val statusLog by RearHubRepository.statusLog.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()
    val rootReady by RearHubRepository.rootReady.collectAsState()

    var resumeTick by remember { mutableIntStateOf(0) }
    var showAppPicker by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
                RearDisplayEngine.refreshStatus(probeRoot = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasUsageAccess = remember(resumeTick) {
        PermissionNavigator.hasUsageAccess(context)
    }

    val rearDisplay = remember(displays) {
        displays.firstOrNull { !it.isDefault }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = "Chọn ứng dụng tự bật màn phụ",
            initialSelected = config.appWakePackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig { it.copy(appWakePackages = picked) }
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Status & Quick Test Card
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Màn hình phụ Mi 11 Ultra",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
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
                    Spacer(Modifier.height(4.dp))
                    when {
                        shizukuState == ShizukuState.READY -> {
                            Text(
                                text = "✓ Đã kết nối Shizuku (không cần Root)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF16A34A)
                            )
                        }
                        rootReady -> {
                            Text(
                                text = "✓ Đã kết nối Root",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF16A34A)
                            )
                        }
                        else -> {
                            val hintText = when (shizukuState) {
                                ShizukuState.PERMISSION_REQUIRED ->
                                    "◐ Đã thấy Shizuku đang chạy — bấm để cấp quyền"
                                ShizukuState.NOT_RUNNING ->
                                    "◐ Đã cài Shizuku nhưng chưa bật — mở app để bắt đầu"
                                ShizukuState.NOT_INSTALLED ->
                                    "◐ Chưa có Root/Shizuku — cần cài Shizuku (không cần Root)"
                                ShizukuState.READY -> ""
                            }
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD97706)
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (shizukuState == ShizukuState.PERMISSION_REQUIRED) {
                                        ShizukuBridge.requestPermission()
                                    } else {
                                        ShizukuBridge.openOrInstallShizuku(context)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when (shizukuState) {
                                        ShizukuState.PERMISSION_REQUIRED -> "Cấp quyền Shizuku ngay"
                                        ShizukuState.NOT_RUNNING -> "Mở Shizuku để Bắt đầu"
                                        ShizukuState.NOT_INSTALLED -> "Cài Shizuku (Không cần Root)"
                                        ShizukuState.READY -> "Shizuku đã sẵn sàng"
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = statusLog,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onWakeRearNow,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Bật sáng màn phụ")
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

        // 2. Show App Icon on Rear Display (First Feature Section)
        item {
            SettingsSection(title = "HIỆN ICON ỨNG DỤNG MÀN PHỤ") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Hiện icon ứng dụng khi mở",
                    subtitle = "Hiện icon app đang mở ở mặt sau vài giây rồi tự ẩn (vẫn hiện khi về màn chính hoặc đổi app khác)",
                    checked = config.showAppIconOnLaunch,
                    onCheckedChange = { enabled ->
                        RearHubRepository.updateConfig { it.copy(showAppIconOnLaunch = enabled) }
                    }
                )
                if (config.showAppIconOnLaunch && !hasUsageAccess) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Cần bật quyền Truy cập dữ liệu sử dụng để nhận biết khi bạn mở hoặc đổi ứng dụng.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFEA580C)
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { PermissionNavigator.openUsageAccess(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở quyền Truy cập dữ liệu sử dụng")
                    }
                }
                if (config.showAppIconOnLaunch) {
                    SettingsDivider()
                    Text(
                        text = "Thời gian hiện icon",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF475569)
                    )
                    Spacer(Modifier.height(8.dp))
                    PillSelector(
                        options = listOf(
                            3 to "3 giây",
                            5 to "5 giây",
                            8 to "8 giây"
                        ),
                        selected = config.appIconDurationSec,
                        onSelect = { sec ->
                            RearHubRepository.updateConfig { it.copy(appIconDurationSec = sec) }
                        }
                    )
                    SettingsDivider()
                    SettingSwitchRow(
                        icon = Icons.Outlined.Home,
                        title = "Hiện cả khi về màn hình chính",
                        subtitle = "Thoát ra màn hình chính cũng sáng icon và cho phép kích hoạt lại khi mở lại app cũ",
                        checked = config.showIconOnHome,
                        onCheckedChange = { enabled ->
                            RearHubRepository.updateConfig { it.copy(showIconOnHome = enabled) }
                        }
                    )
                    SettingsDivider()
                    OutlinedButton(
                        onClick = onTestAppIcon,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Thử hiện icon ngay (${config.appIconDurationSec}s)")
                    }
                }
            }
        }

        // 3. Stock Rear Screen Timeout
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
                        text = "Mặc định Xiaomi là 30 giây. Chọn mức mới để áp dụng ngay cho màn hình phụ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = systemTimeoutMs?.let {
                        "Hệ thống hiện tại: ${formatSystemTimeoutMs(it)}"
                    } ?: "Hệ thống hiện tại: chưa đọc được (mặc định 30s)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0284C7)
                )
                Spacer(Modifier.height(10.dp))
                PillSelector(
                    options = listOf(
                        30 to "30s",
                        60 to "60s",
                        120 to "120s",
                        300 to "5 phút",
                        0 to "Luôn sáng"
                    ),
                    selected = config.timeoutSeconds,
                    onSelect = onSelectTimeout,
                    scrollable = true
                )
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.LightMode,
                    title = "Giữ sáng đủ thời gian đã chọn",
                    subtitle = "Tự giữ sáng màn phụ (displayId phụ) nếu HyperOS tự tắt sớm sau 30s",
                    checked = config.keepAwakeEnforced,
                    onCheckedChange = { enabled ->
                        RearHubRepository.updateConfig { it.copy(keepAwakeEnforced = enabled) }
                    }
                )
            }
        }

        // 3. Auto-wake on App Launch
        item {
            SettingsSection(title = "TỰ SÁNG KHI MỞ ỨNG DỤNG") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Visibility,
                    title = "Tự bật sáng màn hình phụ",
                    subtitle = "Tự đánh thức màn phụ khi bạn mở ứng dụng",
                    checked = config.wakeOnAppLaunch,
                    onCheckedChange = { enabled ->
                        RearHubRepository.updateConfig { it.copy(wakeOnAppLaunch = enabled) }
                    }
                )
                if (config.wakeOnAppLaunch && !hasUsageAccess) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Cần bật quyền Truy cập dữ liệu sử dụng để nhận biết khi bạn mở ứng dụng.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFEA580C)
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { PermissionNavigator.openUsageAccess(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở quyền Truy cập dữ liệu sử dụng")
                    }
                }
                if (config.wakeOnAppLaunch) {
                    SettingsDivider()
                    PillSelector(
                        options = AppWakeMode.entries.map { it to it.label },
                        selected = config.appWakeMode,
                        onSelect = { mode ->
                            RearHubRepository.updateConfig { it.copy(appWakeMode = mode) }
                        }
                    )
                    if (config.appWakeMode == AppWakeMode.SELECTED_APPS) {
                        SettingsDivider()
                        SettingNavRow(
                            icon = Icons.Outlined.Apps,
                            title = "Chọn ứng dụng",
                            value = "${config.appWakePackages.size} app",
                            onClick = { showAppPicker = true }
                        )
                    }
                }
            }
        }
    }
}

private fun formatSystemTimeoutMs(ms: Long): String = when {
    ms >= 2_000_000_000L -> "Luôn sáng"
    ms >= 60_000L && ms % 60_000L == 0L -> "${ms / 60_000L} phút (${ms / 1000L}s)"
    else -> "${ms / 1000L}s"
}
