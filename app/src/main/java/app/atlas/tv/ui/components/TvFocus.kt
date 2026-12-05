package app.atlas.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.ui.theme.AtlasColors

private val TvFocusSpring = spring<Float>(
    dampingRatio = 0.82f,
    stiffness = Spring.StiffnessMediumLow
)

/**
 * TV & touch-friendly primary/secondary pill button with GPU-accelerated focus animation.
 */
@Composable
fun TvPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = TvFocusSpring,
        label = "pillScale"
    )

    val targetBg = when {
        !enabled -> AtlasColors.SurfaceVariant.copy(alpha = 0.5f)
        primary && focused -> AtlasColors.Accent
        primary -> AtlasColors.Accent.copy(alpha = 0.94f)
        focused -> AtlasColors.Blue.copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val bgColor by animateColorAsState(targetValue = targetBg, animationSpec = tween(140), label = "pillBg")

    val targetBorderColor = when {
        focused -> Color.White
        primary -> AtlasColors.Accent
        else -> Color.White.copy(alpha = 0.28f)
    }
    val borderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(140), label = "pillBorder")

    val contentColor = when {
        !enabled -> AtlasColors.TextSecondary
        primary -> AtlasColors.OnAccent
        else -> Color.White
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(contentPadding)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = if (primary || focused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * TV & touch-friendly category/filter chip with smooth focus highlight.
 */
@Composable
fun TvChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = TvFocusSpring,
        label = "chipScale"
    )

    val targetBg = when {
        selected && focused -> AtlasColors.Accent
        selected -> AtlasColors.Accent.copy(alpha = 0.92f)
        focused -> AtlasColors.Blue.copy(alpha = 0.36f)
        else -> AtlasColors.Surface
    }
    val bg by animateColorAsState(targetValue = targetBg, animationSpec = tween(140), label = "chipBg")

    val targetBorderColor = when {
        focused -> Color.White
        selected -> AtlasColors.Accent
        else -> AtlasColors.CardBorder
    }
    val borderColor by animateColorAsState(targetValue = targetBorderColor, animationSpec = tween(140), label = "chipBorder")

    val fg = when {
        selected -> AtlasColors.OnAccent
        focused -> Color.White
        else -> AtlasColors.TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = fg,
                fontSize = 13.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Circular GPU-scaled focus-highlighted icon button for TV remotes & touch.
 */
@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.12f)
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = TvFocusSpring,
        label = "iconScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) AtlasColors.Accent else containerColor,
        animationSpec = tween(140),
        label = "iconBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) Color.White else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(140),
        label = "iconBorder"
    )

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused) AtlasColors.OnAccent else tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Focus-aware option row for TV dialogs (live sources, audio tracks, subtitles).
 */
@Composable
fun TvDialogOptionRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> AtlasColors.Accent.copy(alpha = 0.35f)
            selected -> AtlasColors.Accent.copy(alpha = 0.22f)
            else -> Color.Transparent
        },
        animationSpec = tween(130),
        label = "dialogRowBg"
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = when {
            focused -> BorderStroke(2.dp, Color.White)
            selected -> BorderStroke(1.dp, AtlasColors.Accent)
            else -> null
        },
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Text(
            text = text,
            color = if (focused || selected) Color.White else textColor,
            fontSize = 14.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
        )
    }
}
