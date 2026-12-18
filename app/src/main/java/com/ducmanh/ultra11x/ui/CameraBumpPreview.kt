package com.ducmanh.ultra11x.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ducmanh.ultra11x.data.RearBatteryState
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
    clockString: String,
    notif: RearNotificationItem?,
    media: RearMediaState,
    battery: RearBatteryState,
    torchOn: Boolean,
    pomodoroSec: Int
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

    // Outer ceramic white phone back plate + camera module frame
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left side: Clean light glass camera lenses + 120X periscope + flash pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(216.dp),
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
                    // Top two circular lenses
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CameraLensRing(sizeDp = 58)
                        CameraLensRing(sizeDp = 58)
                    }

                    // Bottom periscope lens + 120X AI CAMERA caption
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE2E8F0))
                                .border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 26.dp, height = 38.dp)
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

            // Dual-tone flash pill between lenses and rear screen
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

            // Right side: Live 126x294 subscreen preview inside crisp light bezel
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(216.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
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
                    // Indicator dots at top
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RearPage.entries.forEach { page ->
                            Box(
                                modifier = Modifier
                                    .size(if (page == config.selectedPage) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (page == config.selectedPage) accent else Color(0xFFCBD5E1)
                                    )
                            )
                        }
                    }

                    when (config.selectedPage) {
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

                        RearPage.BATTERY_TOOLS -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${battery.levelPercent}%",
                                    color = Color(0xFF059669),
                                    fontSize = 16.sp,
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
                                    fontSize = 8.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (torchOn) "Đèn: BẬT" else "Đèn: TẮT",
                                    color = Color(0xFF0F172A),
                                    fontSize = 9.sp
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%02d:%02d",
                                        pomodoroSec / 60,
                                        pomodoroSec % 60
                                    ),
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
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

@Composable
private fun CameraLensRing(sizeDp: Int) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val r = size.minDimension / 2f
        val center = Offset(r, r)
        // Outer metallic silver ring
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFFF1F5F9))
            ),
            radius = r,
            center = center
        )
        // Inner dark optical glass
        drawCircle(
            color = Color(0xFF1E293B),
            radius = r * 0.78f,
            center = center
        )
        // Subtle blue optical coating reflection
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0284C7), Color(0xFF0F172A)),
                center = Offset(r * 0.85f, r * 0.85f),
                radius = r * 0.55f
            ),
            radius = r * 0.45f,
            center = center
        )
        // Tiny lens glint
        drawCircle(
            color = Color(0x88FFFFFF),
            radius = r * 0.12f,
            center = Offset(r * 0.76f, r * 0.72f)
        )
    }
}
