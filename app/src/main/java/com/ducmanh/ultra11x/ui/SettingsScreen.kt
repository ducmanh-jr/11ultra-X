package com.ducmanh.ultra11x.ui

import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.data.RearBackgroundStore
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearPage
import com.ducmanh.ultra11x.display.RearDisplayInspector
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.service.RearDisplayService
import com.ducmanh.ultra11x.ui.components.PillSelector
import com.ducmanh.ultra11x.ui.components.SettingNavRow
import com.ducmanh.ultra11x.ui.components.SettingSwitchRow
import com.ducmanh.ultra11x.ui.components.SettingsDivider
import com.ducmanh.ultra11x.ui.components.SettingsSection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val config by RearHubRepository.config.collectAsState()
    val activePage by RearHubRepository.activePage.collectAsState()
    val displays by RearHubRepository.displays.collectAsState()
    val serviceRunning by RearHubRepository.rearServiceRunning.collectAsState()
    val attached by RearHubRepository.presentationAttached.collectAsState()
    val notif by RearHubRepository.latestNotification.collectAsState()
    val media by RearHubRepository.mediaState.collectAsState()
    val battery by RearHubRepository.batteryState.collectAsState()
    val torchOn by RearHubRepository.torchEnabled.collectAsState()
    val call by RearHubRepository.callState.collectAsState()
    val statusLog by RearHubRepository.statusLog.collectAsState()

    var resumeTick by remember { mutableIntStateOf(0) }
    var clockString by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }
    var showNotifAppPicker by remember { mutableStateOf(false) }
    var showAppWakePicker by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = RearBackgroundStore.importFromUri(context, uri)
                if (path != null) {
                    RearHubRepository.updateConfig { it.copy(bgImagePath = path) }
                }
            }
        }
    }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = RearBackgroundStore.importQr(context, uri)
                if (path != null) {
                    RearHubRepository.updateConfig { it.copy(qrImagePath = path) }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
                RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(context))
        while (true) {
            clockString = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15_000L)
        }
    }

    val hasUsageAccess = remember(resumeTick) {
        PermissionNavigator.hasUsageAccess(context)
    }

    if (showNotifAppPicker) {
        AppPickerDialog(
            title = "Chọn app hiển thị thông báo",
            initialSelected = config.allowedPackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig {
                    it.copy(allowAllNotificationApps = false, allowedPackages = picked)
                }
                showNotifAppPicker = false
            },
            onDismiss = { showNotifAppPicker = false }
        )
    }

    if (showAppWakePicker) {
        AppPickerDialog(
            title = "Tự sáng khi mở ứng dụng",
            initialSelected = config.appWakePackages,
            onConfirm = { picked ->
                RearHubRepository.updateConfig { it.copy(appWakePackages = picked) }
                showAppWakePicker = false
            },
            onDismiss = { showAppWakePicker = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Ceramic White Camera Bump Hero Preview
        item {
            CameraBumpPreview(
                config = config,
                displayPage = activePage,
                clockString = clockString,
                notif = notif,
                media = media,
                battery = battery,
                torchOn = torchOn,
                call = call,
                onPreviewClick = { RearHubRepository.nextPage() }
            )
        }

        // 2. Main Control Card
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Màn hình phụ 11ultra-X",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = when {
                                    attached -> "● Đang hiển thị • $statusLog"
                                    serviceRunning -> "◐ Đang chạy nền • $statusLog"
                                    else -> "○ Đang tắt • $statusLog"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    attached -> Color(0xFF16A34A)
                                    serviceRunning -> Color(0xFFD97706)
                                    else -> Color(0xFF64748B)
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = config.masterEnabled,
                            onCheckedChange = { enabled ->
                                RearHubRepository.updateConfig { it.copy(masterEnabled = enabled) }
                                if (enabled) {
                                    RearDisplayService.start(context)
                                } else {
                                    RearDisplayService.stop(context)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF0284C7),
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFFCBD5E1),
                                uncheckedBorderColor = Color(0xFFCBD5E1)
                            )
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!config.masterEnabled) {
                                    RearHubRepository.updateConfig { it.copy(masterEnabled = true) }
                                    RearDisplayService.start(context)
                                } else {
                                    RearDisplayService.wake(context)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Bật sáng ngay")
                        }
                        OutlinedButton(
                            onClick = {
                                RearHubRepository.setDisplays(RearDisplayInspector.listDisplays(context))
                                if (serviceRunning) {
                                    RearDisplayService.refresh(context)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Quét lại")
                        }
                    }
                }
            }
        }

        // 3. GIAO DIỆN
        item {
            SettingsSection(title = "GIAO DIỆN") {
                Text(
                    text = "Trang mặc định",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                PillSelector(
                    options = RearPage.entries.map { it to it.label },
                    selected = config.selectedPage,
                    onSelect = { page ->
                        RearHubRepository.updateConfig { it.copy(selectedPage = page) }
                    },
                    scrollable = true
                )
                SettingsDivider()
                Text(
                    text = "Màu điểm nhấn",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                val colors = listOf(0xFF0284C7L, 0xFF059669L, 0xFFDB2777L, 0xFFD97706L, 0xFF7C3AEDL)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    colors.forEach { hex ->
                        val selected = config.accentColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) Color(0xFF0F172A) else Color(0xFFE2E8F0),
                                    shape = CircleShape
                                )
                                .clickable {
                                    RearHubRepository.updateConfig { it.copy(accentColorHex = hex) }
                                }
                        )
                    }
                }
                SettingsDivider()
                Text(
                    text = "Nền màn hình phụ",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
                val currentBgBitmap = remember(config.bgImagePath) {
                    config.bgImagePath?.let { p ->
                        try {
                            BitmapFactory.decodeFile(p)?.asImageBitmap()
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val whiteSelected = config.bgImagePath == null
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 70.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(
                                width = if (whiteSelected) 2.dp else 1.dp,
                                color = if (whiteSelected) Color(0xFF0284C7) else Color(0xFFCBD5E1),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                RearBackgroundStore.clear(context)
                                RearHubRepository.updateConfig { it.copy(bgImagePath = null) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Trắng\nsáng",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF475569)
                        )
                    }
                    if (currentBgBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(width = 52.dp, height = 70.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(2.dp, Color(0xFF0284C7), RoundedCornerShape(12.dp))
                        ) {
                            Image(
                                bitmap = currentBgBitmap,
                                contentDescription = "Ảnh nền",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 70.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF0F9FF))
                            .border(1.dp, Color(0xFFBAE6FD), RoundedCornerShape(12.dp))
                            .clickable {
                                wallpaperPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Chọn ảnh",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0369A1)
                            )
                        }
                    }
                }
                SettingsDivider()
                OutlinedTextField(
                    value = config.customAodTagline,
                    onValueChange = { text ->
                        RearHubRepository.updateConfig { it.copy(customAodTagline = text.take(24)) }
                    },
                    label = { Text("Dòng chữ cá nhân") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. CẢM BIẾN & THỜI GIAN SÁNG
        item {
            SettingsSection(title = "CẢM BIẾN & THỜI GIAN SÁNG") {
                SettingSwitchRow(
                    icon = Icons.Outlined.ScreenRotation,
                    title = "Chặn cảm biến lật úp/ngửa",
                    subtitle = if (config.blockFlipSensor) {
                        "Úp hay ngửa máy đều không tự bật/tắt"
                    } else {
                        "Úp máy để tự sáng, ngửa lên để tắt"
                    },
                    checked = config.blockFlipSensor,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(blockFlipSensor = v) }
                    }
                )
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.Vibration,
                    title = "Lắc để bật sáng",
                    subtitle = "Tự bỏ qua khi máy đang trong túi quần",
                    checked = config.shakeToWake,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(shakeToWake = v) }
                    }
                )
                if (config.shakeToWake) {
                    Spacer(Modifier.height(6.dp))
                    PillSelector(
                        options = listOf(0 to "Nhẹ", 1 to "Vừa", 2 to "Mạnh"),
                        selected = config.shakeSensitivity,
                        onSelect = { sens ->
                            RearHubRepository.updateConfig { it.copy(shakeSensitivity = sens) }
                        }
                    )
                }
                SettingsDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.padding(start = 8.dp))
                    Text(
                        text = "Thời gian sáng mỗi lần",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A)
                    )
                }
                Spacer(Modifier.height(8.dp))
                PillSelector(
                    options = listOf(
                        30 to "30s",
                        60 to "60s",
                        120 to "120s",
                        300 to "5 phút",
                        0 to "Luôn sáng"
                    ),
                    selected = config.timeoutSeconds,
                    onSelect = { sec ->
                        RearHubRepository.updateConfig { it.copy(timeoutSeconds = sec) }
                    },
                    scrollable = true
                )
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.Palette,
                    title = "Chống lưu ảnh OLED (Pixel Shift)",
                    subtitle = "Dịch chuyển nhẹ nội dung định kỳ",
                    checked = config.burnInProtection,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(burnInProtection = v) }
                    }
                )
            }
        }

        // 5. TỰ SÁNG THEO SỰ KIỆN
        item {
            SettingsSection(title = "TỰ SÁNG THEO SỰ KIỆN") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Call,
                    title = "Cuộc gọi đến & Đang gọi",
                    subtitle = "Hiển thị tên người gọi và thời lượng",
                    checked = config.wakeOnCall,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(wakeOnCall = v) }
                    }
                )
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Thông báo mới",
                    subtitle = "Sáng khi có tin nhắn đến",
                    checked = config.wakeOnNotification,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(wakeOnNotification = v) }
                    }
                )
                SettingSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Nhận từ TẤT CẢ ứng dụng",
                    checked = config.allowAllNotificationApps,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(allowAllNotificationApps = v) }
                    }
                )
                if (!config.allowAllNotificationApps) {
                    SettingNavRow(
                        icon = Icons.Outlined.Apps,
                        title = "Lọc ứng dụng thông báo",
                        value = "${config.allowedPackages.size} app",
                        onClick = { showNotifAppPicker = true }
                    )
                }
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.Apps,
                    title = "Khi mở ứng dụng",
                    subtitle = "Ví dụ: mở app Ngân hàng tự hiện mã QR",
                    checked = config.wakeOnAppLaunch,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(wakeOnAppLaunch = v) }
                    }
                )
                if (config.wakeOnAppLaunch && !hasUsageAccess) {
                    Text(
                        text = "Cần bật quyền Truy cập dữ liệu sử dụng để nhận biết app đang mở.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFEA580C),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    OutlinedButton(
                        onClick = { PermissionNavigator.openUsageAccess(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở quyền Truy cập dữ liệu sử dụng")
                    }
                }
                SettingNavRow(
                    icon = Icons.Outlined.Apps,
                    title = "Chọn ứng dụng kích hoạt",
                    value = "${config.appWakePackages.size} app",
                    onClick = { showAppWakePicker = true }
                )
                SettingSwitchRow(
                    icon = Icons.Outlined.QrCode2,
                    title = "Hiện mã QR khi mở app đã chọn",
                    checked = config.appWakeShowQr,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(appWakeShowQr = v) }
                    }
                )
                SettingNavRow(
                    icon = Icons.Outlined.QrCode2,
                    title = "Ảnh mã QR",
                    value = if (config.qrImagePath != null) "Đã chọn" else "Chưa chọn",
                    onClick = {
                        qrPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }

        // 6. NĂNG LƯỢNG & CẢNH BÁO
        item {
            SettingsSection(title = "NĂNG LƯỢNG & CẢNH BÁO") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Thermostat,
                    title = "Cảnh báo quá nhiệt",
                    subtitle = "Hiện banner cam khi máy nóng vượt ngưỡng",
                    checked = config.overheatAlert,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(overheatAlert = v) }
                    }
                )
                if (config.overheatAlert) {
                    Spacer(Modifier.height(6.dp))
                    PillSelector(
                        options = listOf(40 to "40°C", 42 to "42°C", 45 to "45°C"),
                        selected = config.overheatThresholdC,
                        onSelect = { t ->
                            RearHubRepository.updateConfig { it.copy(overheatThresholdC = t) }
                        }
                    )
                }
                SettingsDivider()
                SettingSwitchRow(
                    icon = Icons.Outlined.BatteryChargingFull,
                    title = "Báo khi sạc đầy",
                    subtitle = "Nhắc rút sạc khi pin đạt ngưỡng",
                    checked = config.fullChargeAlert,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(fullChargeAlert = v) }
                    }
                )
                if (config.fullChargeAlert) {
                    Spacer(Modifier.height(6.dp))
                    PillSelector(
                        options = listOf(80 to "80%", 90 to "90%", 100 to "100%"),
                        selected = config.fullChargeThreshold,
                        onSelect = { pct ->
                            RearHubRepository.updateConfig { it.copy(fullChargeThreshold = pct) }
                        }
                    )
                }
            }
        }

        // 7. CHẾ ĐỘ NGỦ
        item {
            SettingsSection(title = "CHẾ ĐỘ NGỦ") {
                SettingSwitchRow(
                    icon = Icons.Outlined.Bedtime,
                    title = "Tắt tự động ban đêm",
                    subtitle = "Chặn sáng tự động (trừ cuộc gọi đến)",
                    checked = config.bedtimeEnabled,
                    onCheckedChange = { v ->
                        RearHubRepository.updateConfig { it.copy(bedtimeEnabled = v) }
                    }
                )
                if (config.bedtimeEnabled) {
                    SettingsDivider()
                    SettingNavRow(
                        icon = Icons.Outlined.Bedtime,
                        title = "Bắt đầu",
                        value = formatMinutes(config.bedtimeStartMin),
                        onClick = {
                            val h = config.bedtimeStartMin / 60
                            val m = config.bedtimeStartMin % 60
                            TimePickerDialog(context, { _, hour, min ->
                                RearHubRepository.updateConfig {
                                    it.copy(bedtimeStartMin = hour * 60 + min)
                                }
                            }, h, m, true).show()
                        }
                    )
                    SettingNavRow(
                        icon = Icons.Outlined.Bedtime,
                        title = "Kết thúc",
                        value = formatMinutes(config.bedtimeEndMin),
                        onClick = {
                            val h = config.bedtimeEndMin / 60
                            val m = config.bedtimeEndMin % 60
                            TimePickerDialog(context, { _, hour, min ->
                                RearHubRepository.updateConfig {
                                    it.copy(bedtimeEndMin = hour * 60 + min)
                                }
                            }, h, m, true).show()
                        }
                    )
                }
            }
        }

        // 8. THIẾT BỊ
        item {
            SettingsSection(title = "THIẾT BỊ") {
                Text(
                    text = "Màn hình phát hiện (${displays.size})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                displays.forEach { d ->
                    val isOverride = config.targetDisplayIdOverride == d.displayId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!d.isDefault) {
                                    RearHubRepository.updateConfig {
                                        it.copy(
                                            targetDisplayIdOverride = if (isOverride) null else d.displayId
                                        )
                                    }
                                    if (serviceRunning) {
                                        RearDisplayService.refresh(context)
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ID=${d.displayId} • ${d.name} (${d.widthPx}×${d.heightPx})",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF334155),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = when {
                                d.isDefault -> "Màn chính"
                                isOverride -> "Đã chọn (${d.stateName})"
                                else -> "Phụ (${d.stateName})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!d.isDefault) Color(0xFF0284C7) else Color(0xFF94A3B8),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun formatMinutes(totalMin: Int): String {
    val h = (totalMin / 60).coerceIn(0, 23)
    val m = (totalMin % 60).coerceIn(0, 59)
    return String.format(Locale.US, "%02d:%02d", h, m)
}
