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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.text.style.TextAlign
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
    onTestAppIcon: () -> Unit,
    onActivateBankMode: () -> Unit,
    onEnableDebugBack: () -> Unit,
    onGrantOneTapPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by RearHubRepository.config.collectAsState()
    val displays by RearHubRepository.displays.collectAsState()
    val systemTimeoutMs by RearHubRepository.systemTimeoutMs.collectAsState()
    val statusLog by RearHubRepository.statusLog.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()
    val rootReady by RearHubRepository.rootReady.collectAsState()
    val devStatus by RearHubRepository.devDebugStatus.collectAsState()
    val bankActionBusy by RearHubRepository.bankActionBusy.collectAsState()
    val bankActionFeedback by RearHubRepository.bankActionFeedback.collectAsState()

    var resumeTick by remember { mutableIntStateOf(0) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showBankAppPicker by remember { mutableStateOf(false) }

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
    val hasOneTapPerm = remember(resumeTick, statusLog, bankActionFeedback, bankActionBusy) {
        PermissionNavigator.hasWriteSecureSettings(context)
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

    if (showBankAppPicker) {
        AppPickerDialog(
            title = "Chọn ứng dụng Ngân hàng",
            initialSelected = config.bankAppPackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig { it.copy(bankAppPackages = picked) }
                showBankAppPicker = false
            },
            onDismiss = { showBankAppPicker = false }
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

        // 2. Bank Mode Card (1-tap shutdown of Dev Options, USB & Wi-Fi Debugging)
        item {
            SettingsSection(title = "CHẾ ĐỘ NGÂN HÀNG") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = if (devStatus.isBankSafe) Color(0xFF16A34A) else Color(0xFFD97706),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (devStatus.isBankSafe) {
                            "✓ An toàn vào Ngân hàng (USB & Wi-Fi đã tắt)"
                        } else {
                            "⚠ Đang bật gỡ lỗi — bấm tắt trước khi mở app Ngân hàng"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (devStatus.isBankSafe) Color(0xFF16A34A) else Color(0xFFB45309)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DebugFlagChip("Gỡ lỗi USB", devStatus.usbDebugOn, Modifier.weight(1f))
                    DebugFlagChip("Gỡ lỗi Wi-Fi", devStatus.wifiDebugOn, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                if (!hasOneTapPerm && shizukuState == ShizukuState.READY) {
                    OutlinedButton(
                        enabled = !bankActionBusy,
                        onClick = onGrantOneTapPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (bankActionBusy) "Đang cấp quyền..." else "Cấp quyền bật/tắt 1 chạm (làm 1 lần duy nhất)"
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                } else if (hasOneTapPerm) {
                    Text(
                        text = "✓ Đã cấp quyền bật/tắt 1 chạm (hoạt động trực tiếp)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF16A34A)
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (bankActionFeedback != null) {
                    Text(
                        text = bankActionFeedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (bankActionFeedback!!.startsWith("✓")) {
                            Color(0xFF16A34A)
                        } else {
                            Color(0xFFD97706)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (!devStatus.isBankSafe) {
                    Button(
                        onClick = onActivateBankMode,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Tắt USB & Wi-Fi → Vào Ngân hàng")
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { PermissionNavigator.openDeveloperOptions(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở Tùy chọn nhà phát triển")
                    }
                } else {
                    Button(
                        onClick = onEnableDebugBack,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Bật lại USB & Wi-Fi (1 chạm)")
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { PermissionNavigator.openDeveloperOptions(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Tùy chọn NP")
                        }
                        OutlinedButton(
                            onClick = { ShizukuBridge.openOrInstallShizuku(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mở Shizuku")
                        }
                    }
                }
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.AccountBalance,
                    title = "Tự tắt khi mở app Ngân hàng",
                    subtitle = "Loại trừ app ngân hàng khỏi màn phụ và tự tắt USB & Wi-Fi nếu lỡ quên tắt trước",
                    checked = config.autoBankModeOnAppLaunch,
                    onCheckedChange = { enabled ->
                        RearHubRepository.updateConfig { it.copy(autoBankModeOnAppLaunch = enabled) }
                    }
                )
                SettingNavRow(
                    icon = Icons.Outlined.Apps,
                    title = "Chọn ứng dụng Ngân hàng",
                    value = "${config.bankAppPackages.size} app",
                    onClick = { showBankAppPicker = true }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Mẹo: Thêm tiện ích (Widget) \"Nút bật/tắt Ngân hàng\" ra màn hình chính hoặc thêm ô vào Trung tâm điều khiển để chạm 1 cái bật/tắt ngay!",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B)
                )
            }
        }

        // 3. Show App Icon on Rear Display
        item {
            SettingsSection(title = "HIỆN ICON ỨNG DỤNG MÀN PHỤ") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Hiện icon ứng dụng khi mở",
                    subtitle = "Chỉ hiện icon ứng dụng đang mở ở mặt sau trong vài giây rồi tự ẩn (không hiện khi về màn hình chính)",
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

@Composable
private fun DebugFlagChip(
    label: String,
    isOn: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isOn) Color(0xFFFEF3C7) else Color(0xFFDCFCE7)
    val textColor = if (isOn) Color(0xFFB45309) else Color(0xFF15803D)
    OutlinedCard(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, if (isOn) Color(0xFFFCD34D) else Color(0xFF86EFAC))
    ) {
        Text(
            text = "$label: ${if (isOn) "BẬT" else "TẮT"}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}
