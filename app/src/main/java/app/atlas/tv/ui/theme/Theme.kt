package app.atlas.tv.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AtlasColors {
    val Background = Color(0xFF0A101D)     // Logo deep midnight navy sky
    val Surface = Color(0xFF10192B)        // Elevated dusk slate
    val SurfaceVariant = Color(0xFF18243D) // Hover / focused surface
    val CardBorder = Color(0xFF253554)
    val Accent = Color(0xFFF59879)         // Logo warm coral-peach sunrise
    val OnAccent = Color(0xFF1D0C08)       // High-contrast ink on coral-peach fills
    val Blue = Color(0xFF3B82F6)           // Logo water-reflection blue
    val Violet = Color(0xFFE57A79)         // Logo soft coral-rose badge accent
    val Sky = Color(0xFF7DD3FC)            // Logo mist-blue ripple for metadata/subtitles
    val AccentGold = Color(0xFFF8B477)     // Logo golden-amber for star ratings
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val Success = Color(0xFF34D399)
    val Error = Color(0xFFEF4444)
}

private val DarkScheme = darkColorScheme(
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

private val AtlasTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = AtlasColors.TextPrimary),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AtlasColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = AtlasColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = AtlasColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, color = AtlasColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, color = AtlasColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AtlasColors.TextSecondary)
)

@Composable
fun AtlasTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = AtlasTypography,
        content = content
    )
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
