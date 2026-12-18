package com.ducmanh.ultra11x.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.data.RearBackgroundStore
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearNotificationItem
import com.ducmanh.ultra11x.data.RearPage
import com.ducmanh.ultra11x.display.RearDisplayInspector
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    onNavigateToPermissions: () -> Unit,
    onToggleRearDisplay: () -> Unit,
    onWakeRearDisplay: () -> Unit,
    onManualCheckUpdate: () -> Unit,
    updateStatusMessage: String?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val config by RearHubRepository.config.collectAsState()
    val displays by RearHubRepository.displays.collectAsState()
    val serviceRunning by RearHubRepository.rearServiceRunning.collectAsState()
    val attached by RearHubRepository.presentationAttached.collectAsState()
    val notif by RearHubRepository.latestNotification.collectAsState()
    val media by RearHubRepository.mediaState.collectAsState()
    val battery by RearHubRepository.batteryState.collectAsState()
    val torchOn by RearHubRepository.torchEnabled.collectAsState()
    val pomodoroSec by RearHubRepository.pomodoroSeconds.collectAsState()
    val statusLog by RearHubRepository.statusLog.collectAsState()

    var clockString by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = RearBackgroundStore.importFromUri(context, uri)
                if (savedPath != null) {
                    RearHubRepository.updateConfig { it.copy(bgImagePath = savedPath) }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Ceramic White Mi 11 Ultra Camera Island Hero Preview
        item {
            CameraBumpPreview(
                config = config,
                clockString = clockString,
                notif = notif,
                media = media,
                battery = battery,
                torchOn = torchOn,
                pomodoroSec = pomodoroSec
            )
        }

        // 2. Clean White Studio Control Sheet (Xiaomi-inspired ergonomics, bright minimal style)
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Header row: Title + Status + Apply/Power pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Màn hình phụ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = when {
                                    attached -> "● Đang hiển thị ($statusLog)"
                                    serviceRunning -> "◐ Đang chờ ($statusLog)"
                                    else -> "○ Sẵn sàng • $statusLog"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    attached -> Color(0xFF16A34A)
                                    serviceRunning -> Color(0xFFD97706)
                                    else -> Color(0xFF64748B)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onWakeRearDisplay) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Quét lại",
                                tint = Color(0xFF475569)
                            )
                        }
                        Button(
                            onClick = onToggleRearDisplay,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (serviceRunning) Color(0xFFEF4444) else Color(0xFF0284C7),
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = if (serviceRunning) "Tắt" else "Áp dụng",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Segmented pill tabs for pages
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RearPage.entries.forEach { page ->
                                val selected = config.selectedPage == page
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            RearHubRepository.updateConfig { it.copy(selectedPage = page) }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) Color.White else Color.Transparent,
                                    shadowElevation = if (selected) 2.dp else 0.dp
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = page.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color(0xFF0284C7) else Color(0xFF64748B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Accent color circles
                    Text(
                        text = "Màu điểm nhấn",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(Modifier.height(8.dp))
                    val colors = listOf(0xFF0284C7L, 0xFF059669L, 0xFFDB2777L, 0xFFD97706L, 0xFF7C3AEDL)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        colors.forEach { hex ->
                            val selected = config.accentColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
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

                    Spacer(Modifier.height(16.dp))

                    // Background Wallpaper row (Clean White vs Picked Photo)
                    Text(
                        text = "Nền màn hình phụ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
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
                        // Pure white option
                        val whiteSelected = config.bgImagePath == null
                        Box(
                            modifier = Modifier
                                .size(width = 54.dp, height = 74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .border(
                                    width = if (whiteSelected) 2.5.dp else 1.dp,
                                    color = if (whiteSelected) Color(0xFF0284C7) else Color(0xFFCBD5E1),
                                    shape = RoundedCornerShape(14.dp)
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

                        // Current picked image thumbnail if exists
                        if (currentBgBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(width = 54.dp, height = 74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(2.5.dp, Color(0xFF0284C7), RoundedCornerShape(14.dp))
                            ) {
                                Image(
                                    bitmap = currentBgBitmap,
                                    contentDescription = "Ảnh nền hiện tại",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Photo Picker button (no storage permission needed)
                        Box(
                            modifier = Modifier
                                .size(width = 54.dp, height = 74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF0F9FF))
                                .border(1.dp, Color(0xFFBAE6FD), RoundedCornerShape(14.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Chọn ảnh",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Chọn ảnh",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0369A1)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                RearHubRepository.setLatestNotification(
                                    RearNotificationItem(
                                        key = "test_${System.currentTimeMillis()}",
                                        packageName = context.packageName,
                                        appName = "11ultra-X",
                                        title = "Kiểm tra màn phụ",
                                        text = "Hiển thị sáng rõ trên 126×294!",
                                        timestampMs = System.currentTimeMillis()
                                    )
                                )
                                RearHubRepository.updateConfig { it.copy(selectedPage = RearPage.NOTIFICATION) }
                                onWakeRearDisplay()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Test Thông báo", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onNavigateToPermissions,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cài đặt Quyền", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 3. DisplayManager Inspector
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Màn hình phát hiện (${displays.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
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
                                        onWakeRearDisplay()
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

        // 4. GitHub OTA Updater Card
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
                        Text(
                            text = "Cập nhật qua GitHub",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF0284C7),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "github.com/ducmanh-jr/11ultra-X",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                    if (updateStatusMessage != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = updateStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF0284C7)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onManualCheckUpdate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kiểm tra cập nhật ngay")
                    }
                }
            }
        }
    }
}
