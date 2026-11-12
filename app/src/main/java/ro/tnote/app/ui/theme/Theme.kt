package ro.tnote.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import ro.tnote.app.R

/** Variante de tema dark: fundal, suprafata, suprafata inalta. */
enum class ThemeVariant(@StringRes val label: Int, val bg: Color, val surface: Color, val surfaceHigh: Color) {
    GRAPHITE(R.string.theme_graphite, Color(0xFF0F1115), Color(0xFF181B21), Color(0xFF232830)),
    AMOLED(R.string.theme_amoled, Color(0xFF000000), Color(0xFF0B0B0D), Color(0xFF16161A)),
    MIDNIGHT(R.string.theme_midnight, Color(0xFF0B1020), Color(0xFF131A2E), Color(0xFF1C2542)),
    FOREST(R.string.theme_forest, Color(0xFF0D1410), Color(0xFF151E18), Color(0xFF1F2B24)),
    PLUM(R.string.theme_plum, Color(0xFF140E16), Color(0xFF1D1520), Color(0xFF291D2D)),
}

enum class AccentColor(@StringRes val label: Int, val color: Color) {
    TEAL(R.string.accent_teal, Color(0xFF4FD1C5)),
    AMBER(R.string.accent_amber, Color(0xFFFFB74D)),
    BLUE(R.string.accent_blue, Color(0xFF64B5F6)),
    VIOLET(R.string.accent_violet, Color(0xFFB39DDB)),
    GREEN(R.string.accent_green, Color(0xFF81C784)),
    CORAL(R.string.accent_coral, Color(0xFFFF8A80)),
    PINK(R.string.accent_pink, Color(0xFFF48FB1)),
}

@Composable
fun TNoteTheme(
    variant: ThemeVariant = ThemeVariant.GRAPHITE,
    accent: AccentColor = AccentColor.TEAL,
    content: @Composable () -> Unit,
) {
    val scheme = darkColorScheme(
        primary = accent.color,
        onPrimary = Color(0xFF00201D),
        primaryContainer = accent.color.copy(alpha = 0.22f),
        onPrimaryContainer = accent.color,
        secondary = accent.color,
        background = variant.bg,
        onBackground = Color(0xFFE6E8EC),
        surface = variant.surface,
        onSurface = Color(0xFFE6E8EC),
        surfaceVariant = variant.surfaceHigh,
        onSurfaceVariant = Color(0xFFA9AFBA),
        surfaceContainer = variant.surface,
        surfaceContainerHigh = variant.surfaceHigh,
        outline = Color(0xFF3A404B),
        error = Color(0xFFFF6B6B),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
