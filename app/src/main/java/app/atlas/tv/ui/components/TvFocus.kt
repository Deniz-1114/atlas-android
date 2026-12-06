package app.atlas.tv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import app.atlas.tv.ui.theme.isTvDevice

/** Make single-line text fields escapable with a TV remote, even when the on-screen keyboard is open. */
@Composable
fun Modifier.tvTextFieldFocusExit(isTv: Boolean): Modifier {
    if (!isTv) return this
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    return this.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val direction = when (event.key) {
            Key.DirectionDown -> FocusDirection.Down
            Key.DirectionUp -> FocusDirection.Up
            else -> null
        }
        when {
            direction != null -> {
                keyboardController?.hide()
                if (!focusManager.moveFocus(direction)) focusManager.clearFocus(force = true)
                true
            }
            event.key == Key.Back || event.key == Key.Escape -> {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
                true
            }
            else -> false
        }
    }
}

/** TV text entry stays inert while focused; press Select/Enter to open the keyboard. */
class TvTextFieldActivation internal constructor(
    val readOnly: Boolean,
    val modifier: Modifier
)

@Composable
fun rememberTvTextFieldActivation(isTv: Boolean): TvTextFieldActivation {
    var editing by remember(isTv) { mutableStateOf(!isTv) }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing, isTv) {
        if (isTv && editing) keyboardController?.show()
    }

    val activationModifier = if (!isTv) Modifier else Modifier
        .onFocusChanged { state ->
            if (!state.isFocused) {
                editing = false
                keyboardController?.hide()
            }
        }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val activateKey = event.key == Key.DirectionCenter ||
                event.key == Key.Enter || event.key == Key.NumPadEnter
            if (!editing && activateKey) {
                editing = true
                true
            } else if (editing && (event.key == Key.Back || event.key == Key.Escape)) {
                editing = false
                keyboardController?.hide()
                true
            } else {
                false
            }
        }

    return TvTextFieldActivation(readOnly = isTv && !editing, modifier = activationModifier)
}

@Composable
fun Modifier.tvClickable(enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier {
    val interactions = remember { MutableInteractionSource() }
    val useDefaultRipple = !isTvDevice(LocalContext.current)
    return clickable(
        enabled = enabled,
        interactionSource = interactions,
        indication = if (useDefaultRipple) LocalIndication.current else null,
        role = role,
        onClick = onClick
    )
}

/**
 * TV & touch-friendly primary/secondary pill button with fast GPU-only focus scale.
 */
@Composable
fun TvPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1f,
        animationSpec = tween(75),
        label = "pillScale"
    )

    val bgColor = when {
        !enabled -> AtlasColors.SurfaceVariant.copy(alpha = 0.5f)
        primary && focused -> AtlasColors.Accent
        primary -> AtlasColors.Accent.copy(alpha = 0.94f)
        focused -> AtlasColors.Blue.copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val borderColor = when {
        focused -> AtlasColors.TextPrimary
        primary -> AtlasColors.Accent
        else -> Color.White.copy(alpha = 0.28f)
    }
    val contentColor = when {
        !enabled -> AtlasColors.TextSecondary
        primary -> AtlasColors.OnAccent
        else -> AtlasColors.TextPrimary
    }

    Surface(
        shape = AtlasShapes.Pill,
        color = bgColor,
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = text
            }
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
 * TV & touch-friendly category/filter chip with crisp instant border highlight.
 */
@Composable
fun TvChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = tween(75),
        label = "chipScale"
    )

    val bg = when {
        selected && focused -> AtlasColors.Accent
        selected -> AtlasColors.Accent.copy(alpha = 0.92f)
        focused -> AtlasColors.Blue.copy(alpha = 0.36f)
        else -> AtlasColors.Surface
    }
    val borderColor = when {
        focused -> AtlasColors.TextPrimary
        selected -> AtlasColors.Accent
        else -> AtlasColors.CardBorder
    }
    val fg = when {
        selected -> AtlasColors.OnAccent
        focused -> AtlasColors.TextPrimary
        else -> AtlasColors.TextSecondary
    }

    Surface(
        shape = AtlasShapes.Control,
        color = bg,
        border = BorderStroke(if (focused) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(enabled = enabled, onClick = onClick)
            .focusable()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (selected) "$label, seçili" else label
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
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
    tint: Color = AtlasColors.TextPrimary,
    containerColor: Color = AtlasColors.TextPrimary.copy(alpha = 0.12f)
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = tween(75),
        label = "iconScale"
    )

    Surface(
        shape = CircleShape,
        color = if (focused) AtlasColors.Accent else containerColor,
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) AtlasColors.TextPrimary else AtlasColors.TextPrimary.copy(alpha = 0.16f)),
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = contentDescription
            }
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
    textColor: Color = AtlasColors.TextPrimary
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> AtlasColors.Accent.copy(alpha = 0.35f)
        selected -> AtlasColors.Accent.copy(alpha = 0.22f)
        else -> Color.Transparent
    }

    Surface(
        shape = AtlasShapes.Control,
        color = bg,
        border = when {
            focused -> BorderStroke(2.dp, AtlasColors.TextPrimary)
            selected -> BorderStroke(1.dp, AtlasColors.Accent)
            else -> null
        },
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .tvClickable(onClick = onClick)
            .focusable()
    ) {
        Text(
            text = text,
            color = if (focused || selected) AtlasColors.OnAccent else textColor,
            fontSize = 14.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
        )
    }
}
