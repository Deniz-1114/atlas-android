package app.ufuk.tv.ui.theme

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

object UfukColors {
    val Background = Color(0xFF0A0E17)
    val Surface = Color(0xFF131926)
    val SurfaceVariant = Color(0xFF1C2436)
    val CardBorder = Color(0xFF28334A)
    val Accent = Color(0xFFFF5A36)
    val AccentGold = Color(0xFFFFB020)
    val Sky = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val Success = Color(0xFF22C55E)
    val Error = Color(0xFFEF4444)
}

private val DarkScheme = darkColorScheme(
    primary = UfukColors.Accent,
    onPrimary = Color.White,
    secondary = UfukColors.Sky,
    onSecondary = Color.Black,
    tertiary = UfukColors.AccentGold,
    background = UfukColors.Background,
    onBackground = UfukColors.TextPrimary,
    surface = UfukColors.Surface,
    onSurface = UfukColors.TextPrimary,
    surfaceVariant = UfukColors.SurfaceVariant,
    onSurfaceVariant = UfukColors.TextSecondary,
    error = UfukColors.Error
)

private val UfukTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UfukColors.TextPrimary),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = UfukColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = UfukColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = UfukColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, color = UfukColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, color = UfukColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = UfukColors.TextSecondary)
)

@Composable
fun UfukTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = UfukTypography,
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
