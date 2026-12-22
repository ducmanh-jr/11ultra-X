package com.ducmanh.ultra11x.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ducmanh.ultra11x.data.GifClockPosition
import com.ducmanh.ultra11x.data.GifScaleMode
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.GifLibraryManager
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import com.ducmanh.ultra11x.ui.components.HyperOsActionRow
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.ui.components.HyperOsDivider
import com.ducmanh.ultra11x.ui.components.HyperOsHeader
import com.ducmanh.ultra11x.ui.components.HyperOsInlineNotice
import com.ducmanh.ultra11x.ui.components.HyperOsNavRow
import com.ducmanh.ultra11x.ui.components.HyperOsOptionSheet
import com.ducmanh.ultra11x.ui.components.HyperOsSectionLabel
import com.ducmanh.ultra11x.ui.components.HyperOsToggleRow
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GifHubScreen(
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val config by RearHubRepository.config.collectAsState()
    val devStatus by RearHubRepository.devDebugStatus.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()
    val rootReady by RearHubRepository.rootReady.collectAsState()
    val gifItems by RearHubRepository.gifItems.collectAsState()
    val downloadBusy by RearHubRepository.gifDownloadBusy.collectAsState()
    val downloadProgress by RearHubRepository.gifDownloadProgress.collectAsState()

    val isPrivileged = shizukuState == ShizukuState.READY || rootReady
    val isMasterOn = config.masterEnabled && !devStatus.isBankSafe
    val canControlRear = isMasterOn && isPrivileged

    var showScaleSheet by remember { mutableStateOf(false) }
    var showClockSheet by remember { mutableStateOf(false) }

    val gifPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                GifLibraryManager.importGifFromUri(context, uri)
            }
        }
    }

    if (showScaleSheet) {
        HyperOsOptionSheet(
            title = "Khung hình GIF (126×294)",
            options = GifScaleMode.entries.map { it to it.label },
            selected = config.gifScaleMode,
            onSelect = { mode ->
                RearHubRepository.updateConfig { it.copy(gifScaleMode = mode) }
                RearHubRepository.showNotice("✓ Khung hình: ${mode.label}")
            },
            onDismiss = { showScaleSheet = false }
        )
    }

    if (showClockSheet) {
        HyperOsOptionSheet(
            title = "Đồng hồ trên GIF",
            options = GifClockPosition.entries.map { it to it.label },
            selected = config.gifClockPosition,
            onSelect = { pos ->
                RearHubRepository.updateConfig { it.copy(gifClockPosition = pos) }
                RearHubRepository.showNotice("✓ Đồng hồ: ${pos.label}")
            },
            onDismiss = { showClockSheet = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOsColors.Background)
    ) {
        item {
            HyperOsHeader(
                title = "Kho GIF",
                showLiveDot = canControlRear && config.gifModeEnabled,
                onRefresh = onRefresh
            )
        }

        item {
            HyperOsToggleRow(
                title = "Phát GIF xoay vòng ngẫu nhiên",
                checked = config.gifModeEnabled,
                dimmed = !isMasterOn,
                onCheckedChange = { enabled ->
                    RearHubRepository.updateConfig { it.copy(gifModeEnabled = enabled) }
                    RearHubRepository.showNotice(
                        if (enabled) "✓ Đã bật GIF xoay vòng" else "✓ Đã tắt GIF xoay vòng"
                    )
                }
            )
        }

        item {
            HyperOsActionRow(
                title = "Tải bộ GIF Doraemon (126×294)",
                actionLabel = if (downloadBusy) "Đang tải" else "Tải ngay",
                primary = true,
                busy = downloadBusy,
                onAction = {
                    scope.launch {
                        GifLibraryManager.downloadResourcePack(context)
                    }
                }
            )
        }

        if (!downloadProgress.isNullOrBlank()) {
            item {
                HyperOsInlineNotice(text = downloadProgress!!, isError = false)
            }
        }

        item {
            HyperOsActionRow(
                title = "Thêm GIF từ điện thoại",
                actionLabel = "Chọn file",
                primary = false,
                onAction = { gifPickerLauncher.launch("image/gif") }
            )
        }

        item { HyperOsDivider() }
        item { HyperOsSectionLabel("Tùy chỉnh hiển thị") }

        item {
            HyperOsNavRow(
                title = "Khung hình GIF",
                value = config.gifScaleMode.label,
                onClick = { showScaleSheet = true }
            )
        }

        item {
            HyperOsNavRow(
                title = "Đồng hồ trên GIF",
                value = config.gifClockPosition.label,
                onClick = { showClockSheet = true }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Rung nhẹ khi thao tác",
                checked = config.gifHapticEnabled,
                onCheckedChange = { enabled ->
                    RearHubRepository.updateConfig { it.copy(gifHapticEnabled = enabled) }
                }
            )
        }

        item { HyperOsDivider() }
        val enabledCount = gifItems.count { it.enabled }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CHỌN GIF HIỂN THỊ ($enabledCount/${gifItems.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    color = HyperOsColors.TextSecondary
                )
                if (gifItems.isNotEmpty()) {
                    Row {
                        TextButton(onClick = { GifLibraryManager.setAllGifsEnabled(true) }) {
                            Text("Chọn hết", color = HyperOsColors.Accent, fontSize = 12.sp)
                        }
                        TextButton(onClick = { GifLibraryManager.setAllGifsEnabled(false) }) {
                            Text("Bỏ chọn", color = HyperOsColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (gifItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Chưa có GIF nào. Bấm 'Tải ngay' ở trên để tải bộ GIF Doraemon hoặc chọn file GIF từ máy.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = HyperOsColors.TextSecondary
                    )
                }
            }
        } else {
            items(gifItems, key = { it.id }) { item ->
                val sizeKb = (File(item.filePath).length() / 1024L).coerceAtLeast(1L)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { GifLibraryManager.toggleGifEnabled(item.id, !item.enabled) }
                        .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Checkbox(
                        checked = item.enabled,
                        onCheckedChange = { checked ->
                            GifLibraryManager.toggleGifEnabled(item.id, checked)
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = HyperOsColors.Accent,
                            uncheckedColor = HyperOsColors.TextSecondary
                        )
                    )
                    GifMiniPreview(
                        filePath = item.filePath,
                        modifier = Modifier
                            .width(26.dp)
                            .height(60.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (item.enabled) HyperOsColors.TextPrimary else HyperOsColors.TextDisabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${sizeKb} KB • ${if (item.enabled) "Đã chọn phát" else "Bỏ chọn"}",
                            fontSize = 12.sp,
                            color = HyperOsColors.TextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                if (!canControlRear) {
                                    RearHubRepository.showNotice("Cần bật 11ultra-X & Shizuku để thử trên màn phụ", isError = true)
                                } else {
                                    RearDisplayEngine.showGifPreviewAsync(item)
                                }
                            }
                        ) {
                            Text("Thử", color = HyperOsColors.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(
                            onClick = { GifLibraryManager.deleteGif(item.id) }
                        ) {
                            Text("Xóa", color = HyperOsColors.Error, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                HyperOsDivider()
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun GifMiniPreview(
    filePath: String,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        },
        update = { imageView ->
            val currentTag = imageView.tag as? String
            if (currentTag == filePath) return@AndroidView
            (imageView.drawable as? AnimatedImageDrawable)?.stop()
            imageView.tag = filePath
            val file = File(filePath)
            if (file.exists() && file.length() >= 32L) {
                try {
                    val src = ImageDecoder.createSource(file)
                    val drawable = ImageDecoder.decodeDrawable(src) { decoder, _, _ ->
                        decoder.setTargetSize(63, 147)
                    }
                    imageView.setImageDrawable(drawable)
                    (drawable as? AnimatedImageDrawable)?.start()
                } catch (_: Exception) {
                    imageView.setImageDrawable(null)
                }
            } else {
                imageView.setImageDrawable(null)
            }
        },
        onRelease = { imageView ->
            (imageView.drawable as? AnimatedImageDrawable)?.stop()
            imageView.setImageDrawable(null)
        }
    )
}
