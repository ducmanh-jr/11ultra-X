package com.ducmanh.ultra11x.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ducmanh.ultra11x.data.RearBatteryState
import com.ducmanh.ultra11x.data.RearCallState
import com.ducmanh.ultra11x.data.RearHubConfig
import com.ducmanh.ultra11x.data.RearMediaState
import com.ducmanh.ultra11x.data.RearNotificationItem
import com.ducmanh.ultra11x.data.RearPage
import java.util.Locale

/**
 * Ceramic White Mi 11 Ultra camera-bump silhouette with live 126x294 rear display preview.
 */
@Composable
fun CameraBumpPreview(
    config: RearHubConfig,
    displayPage: RearPage,
    clockString: String,
    notif: RearNotificationItem?,
    media: RearMediaState,
    battery: RearBatteryState,
    torchOn: Boolean,
    call: RearCallState?,
    onPreviewClick: () -> Unit
) {
    val accent = Color(config.accentColorHex)
    val bgBitmap = remember(config.bgImagePath) {
        config.bgImagePath?.let { path ->
            try {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    val qrBitmap = remember(config.qrImagePath) {
        config.qrImagePath?.let { path ->
            try {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color(0x220F172A),
                spotColor = Color(0x220F172A)
            ),
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(206.dp),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CameraLensRing(sizeDp = 56)
                        CameraLensRing(sizeDp = 56)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE2E8F0))
                                .border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 24.dp, height = 36.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF334155), Color(0xFF0F172A))
                                        )
                                    )
                            )
                        }
                        Column {
                            Text(
                                text = "120X",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF334155),
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "12-120mm",
                                fontSize = 8.sp,
                                color = Color(0xFF64748B)
                            )
                            Text(
                                text = "ULTRA VISION",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0284C7)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(9.dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFFF8FAFC))
                        )
                    )
                    .border(1.dp, Color(0xFFE2E8F0), CircleShape)
            )
            Spacer(Modifier.width(10.dp))

            // Interactive 126x294 preview
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(206.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onPreviewClick),
                contentAlignment = Alignment.Center
            ) {
                if (bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xB8FFFFFF))
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (call != null) {
                        Spacer(Modifier.height(4.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = call.appName,
                                color = accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = call.callerName,
                                color = Color(0xFF0F172A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = call.statusText.ifBlank { "Đang gọi..." },
                                color = Color(0xFF059669),
                                fontSize = 9.sp
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            RearPage.entries.forEach { page ->
                                Box(
                                    modifier = Modifier
                                        .size(if (page == displayPage) 6.dp else 4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (page == displayPage) accent else Color(0xFFCBD5E1)
                                        )
                                )
                            }
                        }

                        when (displayPage) {
                            RearPage.CLOCK -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = clockString,
                                        color = Color(0xFF0F172A),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = config.customAodTagline.ifBlank { "11ultra-X" },
                                        color = accent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${battery.levelPercent}%",
                                        color = Color(0xFF059669),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            RearPage.ENERGY -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier.size(54.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val ringColor = when {
                                            battery.levelPercent >= 50 -> Color(0xFF059669)
                                            battery.levelPercent >= 20 -> Color(0xFF0284C7)
                                            else -> Color(0xFFEA580C)
                                        }
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawArc(
                                                color = Color(0xFFE2E8F0),
                                                startAngle = -90f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                style = Stroke(width = 6.dp.toPx())
                                            )
                                            drawArc(
                                                color = ringColor,
                                                startAngle = -90f,
                                                sweepAngle = (battery.levelPercent / 100f) * 360f,
                                                useCenter = false,
                                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                        Text(
                                            text = "${battery.levelPercent}%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "⚡%.1fW • %.0f°C",
                                            battery.wattageWatts,
                                            battery.tempCelsius
                                        ),
                                        color = Color(0xFF0F172A),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (torchOn) "Đèn: BẬT" else "Chạm để đổi",
                                        color = Color(0xFF64748B),
                                        fontSize = 8.sp
                                    )
                                }
                            }

                            RearPage.NOTIFICATION -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = notif?.appName ?: "11ultra-X",
                                        color = accent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = notif?.title ?: "Tin nhắn mẫu",
                                        color = Color(0xFF0F172A),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = notif?.text ?: "Thông báo sẽ hiện ở đây",
                                        color = Color(0xFF475569),
                                        fontSize = 9.sp,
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
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = media.artist,
                                        color = Color(0xFF64748B),
                                        fontSize = 9.sp,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (media.isPlaying) "⏮ ❚❚ ⏭" else "⏮ ▶ ⏭",
                                        color = accent,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            RearPage.QR -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap,
                                            contentDescription = "Mã QR",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(68.dp)
                                                .background(Color.White)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Quét mã QR",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF475569)
                                        )
                                    } else {
                                        Text(
                                            text = "Chưa chọn\nmã QR",
                                            fontSize = 9.sp,
                                            textAlign = TextAlign.Center,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "◀   ▶",
                            fontSize = 8.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraLensRing(sizeDp: Int) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val r = size.minDimension / 2f
        val center = Offset(r, r)
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFFF1F5F9))
            ),
            radius = r,
            center = center
        )
        drawCircle(
            color = Color(0xFF1E293B),
            radius = r * 0.78f,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0284C7), Color(0xFF0F172A)),
                center = Offset(r * 0.85f, r * 0.85f),
                radius = r * 0.55f
            ),
            radius = r * 0.45f,
            center = center
        )
        drawCircle(
            color = Color(0x88FFFFFF),
            radius = r * 0.12f,
            center = Offset(r * 0.76f, r * 0.72f)
        )
    }
}
