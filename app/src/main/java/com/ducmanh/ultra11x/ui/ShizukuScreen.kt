package com.ducmanh.ultra11x.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.ducmanh.ultra11x.data.BankBlockReason
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.root.RootManager
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import com.ducmanh.ultra11x.ui.components.HyperOsActionRow
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.ui.components.HyperOsDivider
import com.ducmanh.ultra11x.ui.components.HyperOsGuideSheet
import com.ducmanh.ultra11x.ui.components.HyperOsHeader
import com.ducmanh.ultra11x.ui.components.HyperOsInlineNotice
import com.ducmanh.ultra11x.ui.components.HyperOsNavRow
import com.ducmanh.ultra11x.ui.components.HyperOsSectionLabel
import com.ducmanh.ultra11x.ui.components.HyperOsStepStrip
import com.ducmanh.ultra11x.ui.components.HyperOsToggleRow

private const val ADB_GRANT_CMD =
    "adb shell pm grant com.ducmanh.ultra11x android.permission.WRITE_SECURE_SETTINGS"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShizukuScreen(
    onRefresh: () -> Unit,
    onGrantOneTapPermission: () -> Unit,
    onActivateBankMode: () -> Unit,
    onEnableDebugBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by RearHubRepository.config.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()
    val devStatus by RearHubRepository.devDebugStatus.collectAsState()
    val bankActionBusy by RearHubRepository.bankActionBusy.collectAsState()
    val bankActionFeedback by RearHubRepository.bankActionFeedback.collectAsState()
    val hasOneTapPerm by RearHubRepository.hasOneTapPermission.collectAsState()
    val lastRawError by RearHubRepository.lastRawError.collectAsState()

    var resumeTick by remember { mutableIntStateOf(0) }
    var showBankAppPicker by remember { mutableStateOf(false) }
    var showAdbSheet by remember { mutableStateOf(false) }
    var showTipsSheet by remember { mutableStateOf(false) }
    var showWidgetSheet by remember { mutableStateOf(false) }
    var widgetPinBlocked by remember { mutableStateOf(false) }
    var activeBlockGuide by remember { mutableStateOf<BankBlockReason?>(null) }
    var suPresent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        RearHubRepository.bankBlockEvents.collect { reason ->
            activeBlockGuide = reason
        }
    }

    LaunchedEffect(resumeTick) {
        suPresent = RootManager.isSuBinaryPresent()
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

    val wifiConnected = remember(resumeTick, devStatus) {
        PermissionNavigator.isWifiConnected(context)
    }

    if (showBankAppPicker) {
        AppPickerDialog(
            title = "App Ngân hàng",
            initialSelected = config.bankAppPackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig { it.copy(bankAppPackages = picked) }
                showBankAppPicker = false
            },
            onDismiss = { showBankAppPicker = false }
        )
    }

    activeBlockGuide?.let { reason ->
        when (reason) {
            BankBlockReason.NEED_WIFI -> HyperOsGuideSheet(
                title = "Cần kết nối Wi-Fi",
                message = "Android 14 chỉ cho phép bật Gỡ lỗi Wi-Fi khi máy đang nối mạng Wi-Fi (hoặc điểm phát sóng không cần internet).",
                steps = listOf(
                    1 to "Kết nối Wi-Fi hoặc hotspot tạm",
                    2 to "Quay lại gạt bật Gỡ lỗi Wi-Fi"
                ),
                primaryLabel = "Mở cài đặt Wi-Fi",
                onPrimary = { PermissionNavigator.openWifiSettings(context) },
                onDismiss = { activeBlockGuide = null }
            )
            BankBlockReason.NEED_ONE_TAP_PERMISSION -> HyperOsGuideSheet(
                title = "Cần cấp quyền bật/tắt 1 chạm",
                message = "Cấp đúng 1 lần duy nhất để gạt USB & Wi-Fi trực tiếp mà không phải vào Cài đặt.",
                steps = listOf(
                    1 to "Bật Shizuku rồi bấm Cấp (hoặc dùng cáp USB)",
                    2 to "Nếu HyperOS chặn, bật 'Gỡ lỗi USB (Cài đặt bảo mật)'"
                ),
                primaryLabel = "Xem lệnh cáp USB (ADB)",
                onPrimary = { showAdbSheet = true },
                secondaryLabel = "Mở Tùy chọn nhà phát triển",
                onSecondary = { PermissionNavigator.openDeveloperOptions(context) },
                onDismiss = { activeBlockGuide = null }
            )
            BankBlockReason.NEED_MIUI_SECURITY_SETTING -> HyperOsGuideSheet(
                title = "HyperOS đang chặn thao tác",
                message = "Xem chi tiết lỗi thật bên dưới — bạn có thể sao chép gửi lại để xử lý đúng nguyên nhân.",
                steps = listOf(
                    1 to "Thử tắt rồi bật lại 'Gỡ lỗi USB (Cài đặt bảo mật)'",
                    2 to "Mở Shizuku bấm khởi động lại dịch vụ"
                ),
                rawError = lastRawError,
                onCopyRawError = {
                    if (!lastRawError.isNullOrBlank()) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("ultra11x_error", lastRawError))
                        Toast.makeText(context, "Đã sao chép lỗi", Toast.LENGTH_SHORT).show()
                    }
                },
                primaryLabel = "Mở Tùy chọn nhà phát triển",
                onPrimary = { PermissionNavigator.openDeveloperOptions(context) },
                secondaryLabel = "Xem lệnh cáp USB (ADB)",
                onSecondary = { showAdbSheet = true },
                onDismiss = { activeBlockGuide = null }
            )
        }
    }

    if (showAdbSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAdbSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cấp bằng cáp USB (1 lần)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = HyperOsColors.TextPrimary
                    )
                    Text(
                        text = "Sao chép",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HyperOsColors.Accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("adb_grant", ADB_GRANT_CMD))
                                Toast.makeText(context, "Đã sao chép lệnh ADB", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Cắm máy vào PC, chạy đúng 1 lệnh bên dưới để bật/tắt USB & Wi-Fi 1 chạm vĩnh viễn (không mất khi khởi động lại):",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HyperOsColors.TextSecondary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(12.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = ADB_GRANT_CMD,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HyperOsColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showWidgetSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showWidgetSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Nút bật/tắt ngoài màn hình chính",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = HyperOsColors.TextPrimary
                )
                Text(
                    text = "Chạm 1 lần ngoài màn hình chính để tắt Gỡ lỗi vào Ngân hàng, chạm lại để bật Gỡ lỗi dùng màn phụ.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = HyperOsColors.TextSecondary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Xem trước tiện ích (2×1)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HyperOsColors.TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WidgetPreviewCard(
                            modifier = Modifier.weight(1f),
                            title = "Gỡ lỗi BẬT",
                            subtitle = "Chạm tắt USB & Wi-Fi",
                            isSafe = false
                        )
                        WidgetPreviewCard(
                            modifier = Modifier.weight(1f),
                            title = "Ngân hàng",
                            subtitle = "An toàn • Chạm bật lại",
                            isSafe = true
                        )
                    }
                    WidgetPreviewCard(
                        modifier = Modifier.fillMaxWidth(),
                        title = "Sáng ngay",
                        subtitle = "Chạm bật màn phụ",
                        isSafe = false,
                        isWakeWidget = true
                    )
                }

                if (!hasOneTapPerm) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFFFFBEB))
                            .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cần cấp quyền 1 chạm để nút hoạt động nhanh",
                            fontSize = 12.5.sp,
                            color = Color(0xFF92400E),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Cấp ngay",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HyperOsColors.Accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onGrantOneTapPermission() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (widgetPinBlocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(HyperOsColors.SurfaceHint)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Launcher HyperOS đang chặn tự ghim — thêm thủ công:",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HyperOsColors.TextPrimary
                        )
                        Text(
                            text = "1. Nhấn giữ vùng trống trên màn hình chính\n2. Chọn Tiện ích → 11ultra-X → chọn nút muốn thêm",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = HyperOsColors.TextSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(HyperOsColors.Accent)
                            .clickable {
                                val pinned = PermissionNavigator.requestPinBankWidget(context)
                                if (pinned) {
                                    widgetPinBlocked = false
                                    showWidgetSheet = false
                                    Toast.makeText(
                                        context,
                                        "✓ Đã gửi yêu cầu thêm nút Ngân hàng",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    widgetPinBlocked = true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Thêm nút Ngân hàng",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFFEEF4FF))
                            .clickable {
                                val pinned = PermissionNavigator.requestPinWakeRearWidget(context)
                                if (pinned) {
                                    widgetPinBlocked = false
                                    showWidgetSheet = false
                                    Toast.makeText(
                                        context,
                                        "✓ Đã gửi yêu cầu thêm nút Sáng ngay",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    widgetPinBlocked = true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Thêm Sáng ngay",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HyperOsColors.Accent
                        )
                    }
                }
            }
        }
    }

    if (showTipsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTipsSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Tối ưu Shizuku (HyperOS)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = HyperOsColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(6.dp))
                HyperOsStepStrip(
                    listOf(
                        1 to "Tắt hạn chế pin Shizuku (tránh kẹt khởi động)",
                        2 to "Bật Gỡ lỗi USB (Cài đặt bảo mật) khi cấp 1 chạm",
                        3 to "Ghim Widget Ngân hàng ra màn hình chính",
                        4 to "Mẹo tự chạy: bản fork thedjchi/Shizuku hỗ trợ auto-start"
                    )
                )
                HyperOsNavRow(
                    title = "Thông tin pin Shizuku",
                    onClick = {
                        showTipsSheet = false
                        if (!PermissionNavigator.openShizukuAppDetails(context)) {
                            Toast.makeText(context, "Chưa cài Shizuku", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                HyperOsNavRow(
                    title = "Mở Tùy chọn nhà phát triển",
                    onClick = {
                        showTipsSheet = false
                        PermissionNavigator.openDeveloperOptions(context)
                    }
                )
                HyperOsNavRow(
                    title = "Thêm Widget ra màn hình chính",
                    onClick = {
                        showTipsSheet = false
                        if (!PermissionNavigator.requestPinBankWidget(context)) {
                            Toast.makeText(
                                context,
                                "Giữ màn hình chính → Tiện ích → Nút bật/tắt Ngân hàng",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }

    val isShizukuReady = shizukuState == ShizukuState.READY
    val isBankModeActive = devStatus.isBankSafe

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOsColors.Background)
    ) {
        item {
            HyperOsHeader(
                title = "Shizuku",
                showLiveDot = isShizukuReady,
                onRefresh = onRefresh
            )
        }

        // State-driven top action (max 1 blue pill per screen!)
        when {
            shizukuState == ShizukuState.NOT_INSTALLED -> {
                item {
                    HyperOsActionRow(
                        title = "Ứng dụng Shizuku",
                        actionLabel = "Cài",
                        primary = true,
                        onAction = { ShizukuBridge.openOrInstallShizuku(context) }
                    )
                }
            }
            shizukuState == ShizukuState.PERMISSION_REQUIRED -> {
                item {
                    HyperOsActionRow(
                        title = "Quyền Shizuku",
                        actionLabel = "Cho phép",
                        primary = true,
                        onAction = { ShizukuBridge.requestPermission() }
                    )
                }
            }
            isShizukuReady && !hasOneTapPerm -> {
                item {
                    HyperOsActionRow(
                        title = "Quyền bật/tắt 1 chạm",
                        actionLabel = "Cấp",
                        primary = true,
                        busy = bankActionBusy,
                        onAction = onGrantOneTapPermission
                    )
                }
                if (!bankActionFeedback.isNullOrBlank()) {
                    item {
                        HyperOsInlineNotice(
                            text = bankActionFeedback!!,
                            isError = !bankActionFeedback!!.startsWith("✓")
                        )
                    }
                }
            }
            (isShizukuReady || hasOneTapPerm) && !isBankModeActive -> {
                item {
                    HyperOsActionRow(
                        title = "Vào Ngân hàng",
                        actionLabel = "Tắt gỡ lỗi",
                        primary = false,
                        onAction = onActivateBankMode
                    )
                }
                if (!isShizukuReady) {
                    item {
                        HyperOsActionRow(
                            title = "Ứng dụng Shizuku",
                            actionLabel = "Mở",
                            primary = true,
                            onAction = { ShizukuBridge.openOrInstallShizuku(context) }
                        )
                    }
                }
            }
            isBankModeActive -> {
                item {
                    HyperOsActionRow(
                        title = "USB & Wi-Fi",
                        actionLabel = "Bật lại",
                        primary = true,
                        onAction = {
                            if (!hasOneTapPerm && !suPresent) {
                                Toast.makeText(
                                    context,
                                    "Chưa có quyền 1 chạm — cấp qua Shizuku hoặc cáp USB",
                                    Toast.LENGTH_SHORT
                                ).show()
                                showAdbSheet = true
                            } else {
                                onEnableDebugBack()
                            }
                        }
                    )
                }
                item {
                    HyperOsNavRow(
                        title = "Mở Shizuku",
                        onClick = { ShizukuBridge.openOrInstallShizuku(context) }
                    )
                }
            }
            else -> {
                item {
                    HyperOsStepStrip(
                        listOf(
                            1 to "Bật Gỡ lỗi USB & Wi-Fi bên dưới",
                            2 to "Bấm Mở → chọn Bắt đầu"
                        )
                    )
                }
                item {
                    HyperOsActionRow(
                        title = "Ứng dụng Shizuku",
                        actionLabel = "Mở",
                        primary = true,
                        onAction = { ShizukuBridge.openOrInstallShizuku(context) }
                    )
                }
            }
        }

        if (!(isShizukuReady && !hasOneTapPerm) && !bankActionFeedback.isNullOrBlank()) {
            item {
                HyperOsInlineNotice(
                    text = bankActionFeedback!!,
                    isError = !bankActionFeedback!!.startsWith("✓")
                )
            }
        }

        // Permanent 1-line ADB fallback only shown until WRITE_SECURE_SETTINGS is granted
        if (!hasOneTapPerm) {
            item {
                HyperOsNavRow(
                    title = "Cấp bằng cáp USB (ADB)",
                    value = "1 lần",
                    onClick = { showAdbSheet = true }
                )
            }
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Bật / tắt nhanh") }

        item {
            HyperOsToggleRow(
                title = "Gỡ lỗi USB",
                checked = devStatus.usbDebugOn,
                dimmed = !devStatus.usbDebugOn,
                onCheckedChange = { enable ->
                    RearDisplayEngine.setUsbDebuggingAsync(enable)
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Gỡ lỗi Wi-Fi",
                checked = devStatus.wifiDebugOn,
                dimmed = !devStatus.wifiDebugOn,
                onCheckedChange = { enable ->
                    RearDisplayEngine.setWifiDebuggingAsync(enable)
                }
            )
        }

        if (!wifiConnected && !devStatus.wifiDebugOn) {
            item {
                HyperOsInlineNotice(text = "Cần kết nối mạng Wi-Fi để bật Gỡ lỗi Wi-Fi")
            }
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Ngân hàng") }

        item {
            HyperOsToggleRow(
                title = "Tự tắt khi mở Ngân hàng",
                checked = config.autoBankModeOnAppLaunch,
                dimmed = !config.autoBankModeOnAppLaunch,
                onCheckedChange = { enabled ->
                    RearHubRepository.updateConfig { it.copy(autoBankModeOnAppLaunch = enabled) }
                    RearHubRepository.showNotice(if (enabled) "✓ Đã bật Tự tắt khi mở Ngân hàng" else "✓ Đã tắt Tự tắt khi mở Ngân hàng")
                    if (enabled) {
                        RearDisplayEngine.ensureUsageAccessQuietly()
                        if (config.bankAppPackages.isEmpty()) {
                            showBankAppPicker = true
                        }
                    }
                }
            )
        }

        item {
            HyperOsNavRow(
                title = "App Ngân hàng",
                value = "${config.bankAppPackages.size}",
                dimmed = config.bankAppPackages.isEmpty(),
                onClick = { showBankAppPicker = true }
            )
        }

        item {
            HyperOsNavRow(
                title = "Thêm nút ra màn hình chính",
                value = "Tiện ích 2×1",
                onClick = {
                    widgetPinBlocked = false
                    showWidgetSheet = true
                }
            )
        }

        item {
            HyperOsNavRow(
                title = "Tối ưu Shizuku",
                onClick = { showTipsSheet = true }
            )
        }

        item {
            HyperOsNavRow(
                title = "Tùy chọn nhà phát triển",
                onClick = { PermissionNavigator.openDeveloperOptions(context) }
            )
        }

        if (suPresent) {
            item { HyperOsDivider() }
            item { HyperOsSectionLabel("Root") }
            item {
                HyperOsNavRow(
                    title = "Đã phát hiện Root",
                    onClick = { onRefresh() }
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun WidgetPreviewCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    isSafe: Boolean,
    isWakeWidget: Boolean = false
) {
    val bgColor = if (isSafe) Color(0xFFECFDF5) else Color.White
    val borderColor = if (isSafe) Color(0xFFA7F3D0) else Color(0xFFDCE7FF)
    val badgeColor = if (isSafe) Color(0xFFD1FAE5) else Color(0xFFEFF6FF)
    val iconColor = if (isSafe) Color(0xFF15803D) else HyperOsColors.Accent
    val titleColor = if (isSafe) Color(0xFF065F46) else HyperOsColors.TextPrimary
    val subtitleColor = if (isSafe) Color(0xFF15803D) else HyperOsColors.Accent

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    isSafe -> Icons.Rounded.VerifiedUser
                    isWakeWidget -> Icons.Rounded.WbSunny
                    else -> Icons.Rounded.PowerSettingsNew
                },
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = subtitleColor,
                maxLines = 1
            )
        }
    }
}
