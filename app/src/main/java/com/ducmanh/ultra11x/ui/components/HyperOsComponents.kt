package com.ducmanh.ultra11x.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object HyperOsColors {
    val Background = Color.White
    val Accent = Color(0xFF3482FF)
    val SoftFill = Color(0xFFF2F4F7)
    val SurfaceHint = Color(0xFFF7F8FA)
    val TrackOff = Color(0xFFE6E8EC)
    val Divider = Color(0xFFF0F2F5)
    val TextPrimary = Color(0xFF111111)
    val TextSecondary = Color(0xFF7A828F)
    val TextSection = Color(0xFF8E95A2)
    val TextDisabled = Color(0xFF9AA2AF)
    val Chevron = Color(0xFFB0B7C3)
    val NavInactive = Color(0xFF9AA2AF)
    val Error = Color(0xFFDC2626)
}

@Composable
fun HyperOsHeader(
    title: String,
    showLiveDot: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 28.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.4).sp,
                color = HyperOsColors.TextPrimary
            )
            if (showLiveDot) {
                Spacer(Modifier.width(9.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(HyperOsColors.Accent)
                )
            }
        }
        if (onRefresh != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(HyperOsColors.SoftFill)
                    .clickable(onClick = onRefresh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Quét lại",
                    tint = HyperOsColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun HyperOsSectionLabel(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = HyperOsColors.TextSection,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
fun HyperOsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        thickness = 1.dp,
        color = HyperOsColors.Divider
    )
}

@Composable
fun HyperOsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) HyperOsColors.Accent else HyperOsColors.TrackOff,
        animationSpec = tween(durationMillis = 160),
        label = "trackColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 19.dp else 0.dp,
        animationSpec = tween(durationMillis = 160),
        label = "thumbOffset"
    )

    Box(
        modifier = modifier
            .width(46.dp)
            .height(27.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .size(21.dp)
                .shadow(elevation = 1.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun HyperOsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    dimmed: Boolean = !checked
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .alpha(if (dimmed) 0.42f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = HyperOsColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        HyperOsSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun HyperOsNavRow(
    title: String,
    value: String = "",
    dimmed: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 15.dp)
            .alpha(if (dimmed) 0.42f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = HyperOsColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = HyperOsColors.TextSecondary
                )
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = HyperOsColors.Chevron,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun HyperOsActionRow(
    title: String,
    actionLabel: String,
    primary: Boolean,
    dimmed: Boolean = false,
    busy: Boolean = false,
    onAction: () -> Unit
) {
    val pillBg = when {
        primary && !dimmed -> HyperOsColors.Accent
        else -> HyperOsColors.SoftFill
    }
    val pillFg = when {
        primary && !dimmed -> Color.White
        dimmed -> HyperOsColors.TextDisabled
        else -> HyperOsColors.TextPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !busy, onClick = onAction)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = HyperOsColors.TextPrimary,
            modifier = Modifier
                .weight(1f)
                .alpha(if (dimmed) 0.42f else 1f)
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(pillBg)
                .clickable(enabled = !busy, onClick = onAction)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = pillFg
                )
            } else {
                Text(
                    text = actionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pillFg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun HyperOsInlineNotice(
    text: String,
    isError: Boolean = false
) {
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = if (isError) HyperOsColors.Error else HyperOsColors.TextSecondary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
    )
}

@Composable
fun HyperOsStepStrip(steps: List<Pair<Int, String>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(HyperOsColors.SurfaceHint)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEachIndexed { idx, (num, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(if (idx == 0) HyperOsColors.Accent else HyperOsColors.TextPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = num.toString(),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    fontSize = 12.5.sp,
                    color = Color(0xFF4B5563)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> HyperOsOptionSheet(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = HyperOsColors.TextPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onSelect(value)
                            onDismiss()
                        }
                        .padding(horizontal = 6.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        fontSize = 15.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) HyperOsColors.Accent else HyperOsColors.TextPrimary
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = HyperOsColors.Accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HyperOsGuideSheet(
    title: String,
    message: String,
    steps: List<Pair<Int, String>> = emptyList(),
    rawError: String? = null,
    onCopyRawError: (() -> Unit)? = null,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = HyperOsColors.TextPrimary
            )
            Text(
                text = message,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = HyperOsColors.TextSecondary
            )
            if (!rawError.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onCopyRawError != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chi tiết lỗi thật",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HyperOsColors.TextSecondary
                            )
                            Text(
                                text = "Sao chép",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HyperOsColors.Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onCopyRawError() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = rawError,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = HyperOsColors.Error
                        )
                    }
                }
            }
            if (steps.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HyperOsColors.SurfaceHint)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    steps.forEachIndexed { idx, (num, text) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(17.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) HyperOsColors.Accent else HyperOsColors.TextPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = num.toString(),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = text,
                                fontSize = 12.5.sp,
                                color = Color(0xFF4B5563)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(HyperOsColors.Accent)
                    .clickable {
                        onDismiss()
                        onPrimary()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = primaryLabel,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            if (secondaryLabel != null && onSecondary != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(HyperOsColors.SoftFill)
                        .clickable {
                            onDismiss()
                            onSecondary()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = secondaryLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HyperOsColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun HyperOsActionBanner(
    message: String,
    isError: Boolean,
    copyText: String?,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isError) Color(0xFFFEF2F2) else Color(0xFF1F2937)
    val fg = if (isError) Color(0xFF991B1B) else Color.White
    val actionColor = if (isError) Color(0xFFDC2626) else Color(0xFF93C5FD)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable { onDismiss() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            fontSize = 12.5.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!copyText.isNullOrBlank()) {
            Text(
                text = "Sao chép",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = actionColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCopy() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
