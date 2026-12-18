package com.ducmanh.ultra11x.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.data.RearNotificationItem
import com.ducmanh.ultra11x.data.RearPage
import com.ducmanh.ultra11x.display.RearDisplayInspector
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Màn hình phụ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = when {
                                attached -> "● Đang hiển thị"
                                serviceRunning -> "◐ Đang chờ"
                                else -> "○ Đang tắt"
                            },
                            color = when {
                                attached -> Color(0xFF16A34A)
                                serviceRunning -> Color(0xFFD97706)
                                else -> Color(0xFF64748B)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = statusLog,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleRearDisplay,
                            modifier = Modifier.weight(1f),
                            colors = if (serviceRunning) {
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFEF4444),
                                    contentColor = Color.White
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            }
                        ) {
                            Text(if (serviceRunning) "Tắt màn phụ" else "Bật màn phụ")
                        }
                        OutlinedButton(onClick = onWakeRearDisplay) {
                            Text("Quét lại")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onNavigateToPermissions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Quyền & Cài đặt hệ thống")
                    }
                }
            }
        }

        // Clean bright Live Preview (126x294)
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Xem trước màn hình sau (126 × 294 px)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(Modifier.height(12.dp))

                    val previewW = if (config.landscapeMode) 252.dp else 108.dp
                    val previewH = if (config.landscapeMode) 108.dp else 252.dp
                    val accent = Color(config.accentColorHex)

                    Box(
                        modifier = Modifier
                            .width(previewW)
                            .height(previewH)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(2.dp, Color(0xFFCBD5E1), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = config.selectedPage.label,
                                fontSize = 9.sp,
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            when (config.selectedPage) {
                                RearPage.CLOCK -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = clockString,
                                            color = Color(0xFF0F172A),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = config.customAodTagline.ifBlank { "11ultra-X" },
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${battery.levelPercent}%",
                                            color = Color(0xFF059669),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                RearPage.NOTIFICATION -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = notif?.appName ?: "11ultra-X",
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = notif?.title ?: "Tin nhắn mẫu",
                                            color = Color(0xFF0F172A),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = notif?.text ?: "Chưa có thông báo mới",
                                            color = Color(0xFF475569),
                                            fontSize = 10.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3
                                        )
                                    }
                                }
                                RearPage.MEDIA -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = media.title,
                                            color = Color(0xFF0F172A),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = media.artist,
                                            color = Color(0xFF64748B),
                                            fontSize = 10.sp,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (media.isPlaying) "⏮  ❚❚  ⏭" else "⏮  ▶  ⏭",
                                            color = accent,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                RearPage.BATTERY_TOOLS -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${battery.levelPercent}%",
                                            color = Color(0xFF059669),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "%.1fW • %.1f°C",
                                                battery.wattageWatts,
                                                battery.tempCelsius
                                            ),
                                            color = Color(0xFF64748B),
                                            fontSize = 9.sp
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (torchOn) "Đèn: BẬT" else "Đèn: TẮT",
                                            color = Color(0xFF0F172A),
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "%02d:%02d",
                                                pomodoroSec / 60,
                                                pomodoroSec % 60
                                            ),
                                            color = accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "◀  • • • •  ▶",
                                fontSize = 9.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RearPage.entries.forEach { page ->
                            FilterChip(
                                selected = config.selectedPage == page,
                                onClick = {
                                    RearHubRepository.updateConfig { it.copy(selectedPage = page) }
                                },
                                label = { Text(page.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
                        }
                    ) {
                        Text("Đẩy thông báo Test ra màn sau")
                    }
                }
            }
        }

        // DisplayManager inspector
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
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

        // GitHub OTA Updater Card
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC)),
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
                        text = "Kho lưu trữ: github.com/ducmanh-jr/11ultra-X",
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
