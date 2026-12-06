package app.atlas.tv.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

private data class AtlasPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBorder: Color,
    val accent: Color,
    val onAccent: Color,
    val blue: Color,
    val violet: Color,
    val sky: Color,
    val accentGold: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val error: Color
)

private fun makePalette(dark: Boolean, colorPalette: String): AtlasPalette {
    val accent = when (colorPalette) {
        "ocean" -> if (dark) Color(0xFF73B7FF) else Color(0xFF1769AA)
        "forest" -> if (dark) Color(0xFF72D6A0) else Color(0xFF18764A)
        "violet" -> if (dark) Color(0xFFC2A0FF) else Color(0xFF7043B5)
        else -> if (dark) Color(0xFFF59879) else Color(0xFFB84D32)
    }
    return if (dark) {
        AtlasPalette(
            background = Color(0xFF0A101D), surface = Color(0xFF10192B),
            surfaceVariant = Color(0xFF1A263B), cardBorder = Color(0xFF34445D),
            accent = accent, onAccent = Color(0xFF17120F),
            blue = if (colorPalette == "ocean") accent else Color(0xFF3B82F6),
            violet = if (colorPalette == "violet") accent else Color(0xFFE57A79),
            sky = Color(0xFF7DD3FC), accentGold = Color(0xFFF8B477),
            textPrimary = Color(0xFFF8FAFC), textSecondary = Color(0xFFB1BDCC),
            success = Color(0xFF34D399), error = Color(0xFFEF6B6B)
        )
    } else {
        AtlasPalette(
            background = Color(0xFFF4F6FA), surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE8EDF4), cardBorder = Color(0xFFCFD7E2),
            accent = accent, onAccent = Color.White,
            blue = if (colorPalette == "ocean") accent else Color(0xFF356FC0),
            violet = if (colorPalette == "violet") accent else Color(0xFF9C5260),
            sky = Color(0xFF2678A5), accentGold = Color(0xFF9B5B00),
            textPrimary = Color(0xFF172233), textSecondary = Color(0xFF526174),
            success = Color(0xFF16764A), error = Color(0xFFB42318)
        )
    }
}

object AtlasColors {
    val Backdrop = Color(0xFF080D16)
    private var current by mutableStateOf(makePalette(dark = true, colorPalette = "coral"))

    val Background get() = current.background
    val Surface get() = current.surface
    val SurfaceVariant get() = current.surfaceVariant
    val CardBorder get() = current.cardBorder
    val Accent get() = current.accent
    val OnAccent get() = current.onAccent
    val Blue get() = current.blue
    val Violet get() = current.violet
    val Sky get() = current.sky
    val AccentGold get() = current.accentGold
    val TextPrimary get() = current.textPrimary
    val TextSecondary get() = current.textSecondary
    val Success get() = current.success
    val Error get() = current.error

    internal fun setTheme(mode: String, colorPalette: String) {
        current = makePalette(dark = mode != "light", colorPalette = colorPalette)
    }
}

object AtlasShapes {
    val Card = RoundedCornerShape(18.dp)
    val Control = RoundedCornerShape(12.dp)
    val Poster = RoundedCornerShape(16.dp)
    val Dialog = RoundedCornerShape(20.dp)
    val Pill = RoundedCornerShape(999.dp)
}

@Composable
fun AtlasTheme(
    themeMode: String = "dark",
    colorPalette: String = "coral",
    content: @Composable () -> Unit
) {
    SideEffect { AtlasColors.setTheme(themeMode, colorPalette) }
    val scheme = if (themeMode == "light") {
        lightColorScheme(
            primary = AtlasColors.Accent,
            onPrimary = AtlasColors.OnAccent,
            secondary = AtlasColors.Blue,
            onSecondary = Color.White,
            tertiary = AtlasColors.Violet,
            onTertiary = Color.White,
            background = AtlasColors.Background,
            onBackground = AtlasColors.TextPrimary,
            surface = AtlasColors.Surface,
            onSurface = AtlasColors.TextPrimary,
            surfaceVariant = AtlasColors.SurfaceVariant,
            onSurfaceVariant = AtlasColors.TextSecondary,
            error = AtlasColors.Error
        )
    } else {
        darkColorScheme(
            primary = AtlasColors.Accent,
            onPrimary = AtlasColors.OnAccent,
            secondary = AtlasColors.Blue,
            onSecondary = Color.White,
            tertiary = AtlasColors.Violet,
            onTertiary = Color.White,
            background = AtlasColors.Background,
            onBackground = AtlasColors.TextPrimary,
            surface = AtlasColors.Surface,
            onSurface = AtlasColors.TextPrimary,
            surfaceVariant = AtlasColors.SurfaceVariant,
            onSurfaceVariant = AtlasColors.TextSecondary,
            error = AtlasColors.Error
        )
    }
    val shapes = Shapes(
        extraSmall = AtlasShapes.Control,
        small = AtlasShapes.Control,
        medium = AtlasShapes.Card,
        large = AtlasShapes.Dialog,
        extraLarge = AtlasShapes.Dialog
    )
    val typography = Typography(
        headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = AtlasColors.TextPrimary),
        headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AtlasColors.TextPrimary),
        titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = AtlasColors.TextPrimary),
        titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AtlasColors.TextPrimary),
        bodyLarge = TextStyle(fontSize = 15.sp, color = AtlasColors.TextPrimary),
        bodyMedium = TextStyle(fontSize = 13.sp, color = AtlasColors.TextSecondary),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AtlasColors.TextSecondary)
    )
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
}

fun isTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

fun mediaTypeLabel(type: String): String = when (type.lowercase()) {
    "movie" -> "FİLM"
    "anime" -> "ANİME"
    "series", "tv" -> "DİZİ"
    else -> type.uppercase()
}
