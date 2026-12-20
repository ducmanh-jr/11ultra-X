package com.ducmanh.ultra11x.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.data.AppWakeMode
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import com.ducmanh.ultra11x.ui.components.HyperOsActionRow
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.ui.components.HyperOsDivider
import com.ducmanh.ultra11x.ui.components.HyperOsGuideSheet
import com.ducmanh.ultra11x.ui.components.HyperOsHeader
import com.ducmanh.ultra11x.ui.components.HyperOsNavRow
import com.ducmanh.ultra11x.ui.components.HyperOsOptionSheet
import com.ducmanh.ultra11x.ui.components.HyperOsSectionLabel
import com.ducmanh.ultra11x.ui.components.HyperOsToggleRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturesScreen(
    onWakeRearNow: () -> Unit,
    onSelectTimeout: (Int) -> Unit,
    onRefresh: () -> Unit,
    onTestAppIcon: () -> Unit,
    onScanSubscreenKeys: () -> Unit,
    onOpenShizukuTab: () -> Unit,
    onOpenPermissionsTab: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by RearHubRepository.config.collectAsState()
    val devStatus by RearHubRepository.devDebugStatus.collectAsState()
    val systemTimeoutMs by RearHubRepository.systemTimeoutMs.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()
    val rootReady by RearHubRepository.rootReady.collectAsState()
    val scanBusy by RearHubRepository.subscreenScanBusy.collectAsState()
    val scanResult by RearHubRepository.subscreenScanResult.collectAsState()
    val stockGestureWakeup by RearHubRepository.stockGestureWakeup.collectAsState()
    val stockFaceUpWakeup by RearHubRepository.stockFaceUpWakeup.collectAsState()
    val lastRawError by RearHubRepository.lastRawError.collectAsState()
    val bankActionBusy by RearHubRepository.bankActionBusy.collectAsState()

    val isPrivileged = shizukuState == ShizukuState.READY || rootReady
    val isMasterOn = config.masterEnabled && !devStatus.isBankSafe
    val canControlRear = isMasterOn && isPrivileged

    var showTimeoutSheet by remember { mutableStateOf(false) }
    var showIconDurationSheet by remember { mutableStateOf(false) }
    var showWakeScopeSheet by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showScanSheet by remember { mutableStateOf(false) }
    var showShizukuGuide by remember { mutableStateOf(false) }
    var showUsageGuide by remember { mutableStateOf(false) }
    var showErrorSheet by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(lastRawError) {
        if (!lastRawError.isNullOrBlank()) {
            showErrorSheet = true
        }
    }

    if (showErrorSheet && !lastRawError.isNullOrBlank()) {
        HyperOsGuideSheet(
            title = "Chi tiết lỗi từ Shizuku",
            message = "Sao chép nội dung bên dưới gửi lại để kiểm tra đúng nguyên nhân trên máy bạn.",
            rawError = lastRawError,
            onCopyRawError = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("ultra11x_error", lastRawError))
                Toast.makeText(context, "Đã sao chép lỗi", Toast.LENGTH_SHORT).show()
            },
            primaryLabel = "Mở Shizuku",
            onPrimary = { ShizukuBridge.openOrInstallShizuku(context) },
            secondaryLabel = "Đóng",
            onSecondary = { RearHubRepository.setLastRawError(null) },
            onDismiss = {
                showErrorSheet = false
                RearHubRepository.setLastRawError(null)
            }
        )
    }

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

    val wifiConnected = remember(resumeTick, shizukuState) {
        PermissionNavigator.isWifiConnected(context)
    }
    val hasUsageAccess = remember(resumeTick, shizukuState) {
        PermissionNavigator.hasUsageAccess(context)
    }

    if (showShizukuGuide) {
        val (title, message, steps, primaryLabel, primaryAction) = when {
            shizukuState == ShizukuState.NOT_INSTALLED -> Quintuple(
                "Cần cài Shizuku",
                "Tính năng này điều khiển trực tiếp màn hình phụ (không cần Root).",
                listOf(1 to "Cài ứng dụng Shizuku miễn phí", 2 to "Mở Shizuku → Ghép nối Gỡ lỗi Wi-Fi → Bắt đầu"),
                "Cài Shizuku",
                { ShizukuBridge.openOrInstallShizuku(context) }
            )
            shizukuState == ShizukuState.PERMISSION_REQUIRED -> Quintuple(
                "Cần cho phép 11ultra-X",
                "Shizuku đang chạy, chỉ còn bước cấp quyền cho ứng dụng.",
                listOf(1 to "Bấm Cho phép bên dưới", 2 to "Chọn Cho phép mọi lúc trong hộp thoại"),
                "Cho phép ngay",
                {
                    ShizukuBridge.requestPermission()
                    Unit
                }
            )
            !wifiConnected -> Quintuple(
                "Cần kết nối Wi-Fi để bật Shizuku",
                "Android 14 yêu cầu có mạng Wi-Fi (hoặc hotspot tạm) để bật lại Gỡ lỗi Wi-Fi và khởi động Shizuku.",
                listOf(1 to "Kết nối Wi-Fi hoặc hotspot tạm", 2 to "Sang tab Shizuku → bật Gỡ lỗi Wi-Fi → bấm Mở"),
                "Mở cài đặt Wi-Fi",
                { PermissionNavigator.openWifiSettings(context) }
            )
            else -> Quintuple(
                "Cần bật Shizuku trước",
                "Shizuku hiện chưa chạy nên chưa gửi được lệnh sang màn hình phụ.",
                listOf(1 to "Sang tab Shizuku → bật Gỡ lỗi USB & Wi-Fi", 2 to "Mở Shizuku → bấm Bắt đầu"),
                "Đi tới tab Shizuku",
                onOpenShizukuTab
            )
        }
        HyperOsGuideSheet(
            title = title,
            message = message,
            steps = steps,
            primaryLabel = primaryLabel,
            onPrimary = primaryAction,
            secondaryLabel = if (shizukuState == ShizukuState.NOT_RUNNING && !wifiConnected) "Đi tới tab Shizuku" else null,
            onSecondary = if (shizukuState == ShizukuState.NOT_RUNNING && !wifiConnected) onOpenShizukuTab else null,
            onDismiss = { showShizukuGuide = false }
        )
    }

    if (showUsageGuide) {
        HyperOsGuideSheet(
            title = "Cần quyền Truy cập sử dụng",
            message = "Ứng dụng cần quyền này để nhận biết khi bạn mở app mới và tự kích hoạt màn phụ.",
            steps = listOf(1 to "Vào tab Cấp quyền", 2 to "Gạt bật mục Truy cập sử dụng"),
            primaryLabel = "Đi tới tab Cấp quyền",
            onPrimary = onOpenPermissionsTab,
            onDismiss = { showUsageGuide = false }
        )
    }

    val currentTimeoutSec = remember(systemTimeoutMs, config.timeoutSeconds) {
        when {
            systemTimeoutMs == null -> config.timeoutSeconds
            systemTimeoutMs!! >= 2_000_000_000L -> 0
            else -> (systemTimeoutMs!! / 1000L).toInt()
        }
    }

    if (showTimeoutSheet) {
        HyperOsOptionSheet(
            title = "Tắt sau",
            options = listOf(
                30 to "30 giây",
                60 to "60 giây",
                120 to "2 phút",
                300 to "5 phút",
                0 to "Luôn sáng"
            ),
            selected = currentTimeoutSec,
            onSelect = { sec ->
                if (!isPrivileged) {
                    showShizukuGuide = true
                } else {
                    onSelectTimeout(sec)
                }
            },
            onDismiss = { showTimeoutSheet = false }
        )
    }

    if (showIconDurationSheet) {
        HyperOsOptionSheet(
            title = "Thời gian hiện icon",
            options = listOf(
                3 to "3 giây",
                5 to "5 giây",
                8 to "8 giây"
            ),
            selected = config.appIconDurationSec,
            onSelect = { sec ->
                RearHubRepository.updateConfig { it.copy(appIconDurationSec = sec) }
                RearHubRepository.showNotice("✓ Thời gian hiện icon: ${sec} giây")
            },
            onDismiss = { showIconDurationSheet = false }
        )
    }

    if (showWakeScopeSheet) {
        HyperOsOptionSheet(
            title = "Phạm vi áp dụng",
            options = listOf(
                AppWakeMode.ANY_APP to "Bất kỳ",
                AppWakeMode.SELECTED_APPS to "Đã chọn"
            ),
            selected = config.appWakeMode,
            onSelect = { mode ->
                RearHubRepository.updateConfig { it.copy(appWakeMode = mode) }
                RearHubRepository.showNotice(
                    if (mode == AppWakeMode.ANY_APP) "✓ Phạm vi: Bất kỳ ứng dụng nào" else "✓ Phạm vi: Chỉ app đã chọn"
                )
            },
            onDismiss = { showWakeScopeSheet = false }
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = "Chọn ứng dụng",
            initialSelected = config.appWakePackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig { it.copy(appWakePackages = picked) }
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }

    if (showScanSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showScanSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chẩn đoán toàn hệ thống",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = HyperOsColors.TextPrimary
                    )
                    if (!scanResult.isNullOrBlank()) {
                        Text(
                            text = "Sao chép tất cả",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HyperOsColors.Accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ultra11x_diag", scanResult))
                                    Toast.makeText(context, "Đã sao chép", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = if (scanBusy) "Đang quét..." else (scanResult ?: "Chưa có dữ liệu."),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = Color(0xFF334155)
                        )
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOsColors.Background)
    ) {
        item {
            HyperOsHeader(
                title = "Chức năng",
                showLiveDot = canControlRear,
                onRefresh = onRefresh
            )
        }

        item {
            MasterPowerHeroButton(
                isOn = isMasterOn,
                busy = bankActionBusy,
                onClick = {
                    if (isMasterOn) {
                        RearDisplayEngine.activateBankModeAsync(
                            onFallbackOpenDevOptions = {
                                PermissionNavigator.openDeveloperOptions(context)
                            }
                        )
                    } else {
                        RearDisplayEngine.enableDebuggingAsync(
                            onSuccessOpenShizuku = {
                                if (shizukuState != ShizukuState.READY) {
                                    ShizukuBridge.openOrInstallShizuku(context)
                                }
                            },
                            onFallbackOpenDevOptions = {
                                showShizukuGuide = true
                            }
                        )
                    }
                }
            )
        }

        if (!isMasterOn) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Đã cô lập hoàn toàn • Màn phụ đang chạy 100% mặc định Xiaomi. Mọi tính năng và quyền điều khiển của 11ultra-X đều đang tắt.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = HyperOsColors.TextSecondary
                    )
                }
            }
        } else {
        item {
            HyperOsActionRow(
                title = "Màn phụ mặc định",
                actionLabel = "Khôi phục",
                primary = canControlRear,
                dimmed = !canControlRear,
                onAction = {
                    if (!isMasterOn) {
                        RearHubRepository.showNotice("11ultra-X đang OFF — bấm Bật ngay ở trên để dùng", isError = true)
                    } else if (!isPrivileged) {
                        showShizukuGuide = true
                    } else {
                        onWakeRearNow()
                    }
                }
            )
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Hiển thị") }

        item {
            HyperOsNavRow(
                title = "Tắt sau",
                value = formatTimeoutLabel(currentTimeoutSec),
                dimmed = !isPrivileged,
                onClick = {
                    if (!isPrivileged) showShizukuGuide = true else showTimeoutSheet = true
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Giữ sáng đủ thời gian",
                checked = config.keepAwakeEnforced,
                dimmed = !isPrivileged || !config.keepAwakeEnforced,
                onCheckedChange = { enabled ->
                    if (enabled && !isPrivileged) {
                        showShizukuGuide = true
                    } else {
                        RearHubRepository.updateConfig { it.copy(keepAwakeEnforced = enabled) }
                        RearHubRepository.showNotice(if (enabled) "✓ Đã bật Giữ sáng đủ thời gian" else "✓ Đã tắt Giữ sáng đủ thời gian")
                    }
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Hiện icon ứng dụng",
                checked = config.showAppIconOnLaunch,
                dimmed = !isPrivileged || !config.showAppIconOnLaunch,
                onCheckedChange = { enabled ->
                    if (enabled && !isPrivileged) {
                        showShizukuGuide = true
                        return@HyperOsToggleRow
                    }
                    RearHubRepository.updateConfig { it.copy(showAppIconOnLaunch = enabled) }
                    RearHubRepository.showNotice(if (enabled) "✓ Đã bật Hiện icon ứng dụng" else "✓ Đã tắt Hiện icon ứng dụng")
                    if (enabled) {
                        if (!hasUsageAccess) {
                            RearDisplayEngine.ensureUsageAccessQuietly()
                            showUsageGuide = true
                        }
                    }
                }
            )
        }

        item {
            HyperOsNavRow(
                title = "Thời gian hiện icon",
                value = "${config.appIconDurationSec} giây",
                dimmed = !isPrivileged || !config.showAppIconOnLaunch,
                onClick = { showIconDurationSheet = true }
            )
        }

        if (config.showAppIconOnLaunch) {
            item {
                HyperOsActionRow(
                    title = "Thử hiện icon",
                    actionLabel = "Thử",
                    primary = false,
                    dimmed = !isPrivileged,
                    onAction = {
                        if (!isPrivileged) {
                            showShizukuGuide = true
                        } else {
                            onTestAppIcon()
                        }
                    }
                )
            }
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Cảm biến mặc định") }

        item {
            HyperOsToggleRow(
                title = "Chạm đúp để đánh thức",
                checked = stockGestureWakeup,
                dimmed = !isPrivileged || !stockGestureWakeup,
                onCheckedChange = { enable ->
                    if (!isPrivileged) {
                        showShizukuGuide = true
                    } else {
                        RearDisplayEngine.setStockSensorAsync(
                            key = "subscreen_gesture_wakeup",
                            label = "Chạm đúp để đánh thức",
                            enable = enable
                        )
                    }
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Nghiêng để sáng",
                checked = stockFaceUpWakeup,
                dimmed = !isPrivileged || !stockFaceUpWakeup,
                onCheckedChange = { enable ->
                    if (!isPrivileged) {
                        showShizukuGuide = true
                    } else {
                        RearDisplayEngine.setStockSensorAsync(
                            key = "sub_screen_face_up",
                            label = "Nghiêng để sáng",
                            enable = enable
                        )
                    }
                }
            )
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Thông báo màn phụ") }

        item {
            HyperOsToggleRow(
                title = "Hiện thông báo mới",
                checked = config.showNotificationsOnRear,
                dimmed = !isPrivileged || !config.showNotificationsOnRear,
                onCheckedChange = { enabled ->
                    if (enabled && !isPrivileged) {
                        showShizukuGuide = true
                        return@HyperOsToggleRow
                    }
                    RearHubRepository.updateConfig { it.copy(showNotificationsOnRear = enabled) }
                    if (enabled) {
                        RearDisplayEngine.grantNotificationAccessAsync {
                            PermissionNavigator.openNotificationAccess(context)
                        }
                    } else {
                        RearHubRepository.showNotice("✓ Đã tắt Thông báo màn phụ")
                    }
                }
            )
        }

        if (config.showNotificationsOnRear) {
            item {
                HyperOsToggleRow(
                    title = "Hiện nội dung tin nhắn",
                    checked = config.showNotificationContent,
                    dimmed = !isPrivileged || !config.showNotificationContent,
                    onCheckedChange = { enabled ->
                        RearHubRepository.updateConfig { it.copy(showNotificationContent = enabled) }
                        RearHubRepository.showNotice(
                            if (enabled) "✓ Hiện nội dung thông báo" else "✓ Chỉ hiện icon & tên app"
                        )
                    }
                )
            }

            item {
                HyperOsActionRow(
                    title = "Thử thông báo",
                    actionLabel = "Thử",
                    primary = false,
                    dimmed = !isPrivileged,
                    onAction = {
                        if (!isPrivileged) {
                            showShizukuGuide = true
                        } else {
                            RearDisplayEngine.testRearNotificationPreview()
                        }
                    }
                )
            }
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Khác") }

        item {
            HyperOsToggleRow(
                title = "Tự sáng khi mở app",
                checked = config.wakeOnAppLaunch,
                dimmed = !isPrivileged || !config.wakeOnAppLaunch,
                onCheckedChange = { enabled ->
                    if (enabled && !isPrivileged) {
                        showShizukuGuide = true
                        return@HyperOsToggleRow
                    }
                    RearHubRepository.updateConfig { it.copy(wakeOnAppLaunch = enabled) }
                    RearHubRepository.showNotice(if (enabled) "✓ Đã bật Tự sáng khi mở app" else "✓ Đã tắt Tự sáng khi mở app")
                    if (enabled && !hasUsageAccess) {
                        RearDisplayEngine.ensureUsageAccessQuietly()
                        showUsageGuide = true
                    }
                }
            )
        }

        if (config.wakeOnAppLaunch) {
            item {
                HyperOsNavRow(
                    title = "Phạm vi",
                    value = if (config.appWakeMode == AppWakeMode.ANY_APP) "Bất kỳ" else "Đã chọn",
                    dimmed = !isPrivileged,
                    onClick = { showWakeScopeSheet = true }
                )
            }
            if (config.appWakeMode == AppWakeMode.SELECTED_APPS) {
                item {
                    HyperOsNavRow(
                        title = "Chọn ứng dụng",
                        value = "${config.appWakePackages.size}",
                        dimmed = !isPrivileged,
                        onClick = { showAppPicker = true }
                    )
                }
            }
        }

        item {
            HyperOsNavRow(
                title = "Màn hình phụ Xiaomi",
                onClick = { PermissionNavigator.openMiSubscreenSettings(context) }
            )
        }

        item {
            HyperOsNavRow(
                title = "Quét khóa cảm biến",
                value = "Chẩn đoán",
                onClick = {
                    onScanSubscreenKeys()
                    showScanSheet = true
                }
            )
        }
        } // end if (isMasterOn)

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun MasterPowerHeroButton(
    isOn: Boolean,
    busy: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isOn) HyperOsColors.Accent else HyperOsColors.SoftFill,
        animationSpec = tween(durationMillis = 220),
        label = "masterBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isOn) Color.White else HyperOsColors.TextPrimary,
        animationSpec = tween(durationMillis = 220),
        label = "masterFg"
    )
    val subColor by animateColorAsState(
        targetValue = if (isOn) Color.White.copy(alpha = 0.85f) else HyperOsColors.TextSecondary,
        animationSpec = tween(durationMillis = 220),
        label = "masterSub"
    )
    val badgeBg = if (isOn) Color.White.copy(alpha = 0.22f) else Color.White
    val badgeTint = if (isOn) Color.White else HyperOsColors.TextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(containerColor)
            .then(
                if (!isOn) {
                    Modifier.border(
                        BorderStroke(1.dp, Color(0xFFE2E6ED)),
                        RoundedCornerShape(26.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isOn) "11ultra-X ĐANG BẬT" else "11ultra-X ĐANG TẮT",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                color = contentColor
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    busy -> "Đang chuyển trạng thái..."
                    isOn -> "Chạm để TẮT hết & trả màn phụ mặc định"
                    else -> "Chạm để BẬT (đồng bộ với nút ngoài màn hình)"
                },
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = subColor
            )
        }
        Spacer(Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = badgeTint
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (isOn) "Tắt 11ultra-X" else "Bật 11ultra-X",
                    tint = badgeTint,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

private fun formatTimeoutLabel(seconds: Int): String = when (seconds) {
    0 -> "Luôn sáng"
    30 -> "30 giây"
    60 -> "60 giây"
    120 -> "2 phút"
    300 -> "5 phút"
    else -> "${seconds} giây"
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
