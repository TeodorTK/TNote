package ro.tnote.app.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.R

/** Variante de tema dark: fundal, suprafata, suprafata inalta. */
enum class ThemeVariant(@StringRes val label: Int, val bg: Color, val surface: Color, val surfaceHigh: Color) {
    GRAPHITE(R.string.theme_graphite, Color(0xFF0E1014), Color(0xFF171A20), Color(0xFF1F232B)),
    AMOLED(R.string.theme_amoled, Color(0xFF000000), Color(0xFF0E0F12), Color(0xFF17181C)),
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

/** Culori suplimentare (pe langa MaterialTheme.colorScheme). */
@Immutable
data class TColors(
    val border: Color,
    val divider: Color,
    val muted: Color,
    val faint: Color,
    val onAccent: Color,
    val reminder: Color,
    val danger: Color,
    val sheet: Color,
)

val LocalTColors = staticCompositionLocalOf {
    TColors(Color(0xFF2A2F38), Color(0xFF232832), Color(0xFF9AA3B2), Color(0xFF8A93A3), Color(0xFF062A27), Color(0xFFFFC266), Color(0xFFFF7A7A), Color(0xFF13161B))
}

object T {
    val colors: TColors @Composable get() = LocalTColors.current
}

/** Font pentru titluri (inclus in aplicatie, functioneaza offline). */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Display = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val Typo = Typography().let { t ->
    t.copy(
        headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.5).sp),
        headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
        headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun TNoteTheme(
    variant: ThemeVariant = ThemeVariant.GRAPHITE,
    accent: AccentColor = AccentColor.TEAL,
    content: @Composable () -> Unit,
) {
    val text = Color(0xFFECEEF2)
    val scheme = darkColorScheme(
        primary = accent.color,
        onPrimary = Color(0xFF0B1214),
        primaryContainer = accent.color.copy(alpha = 0.16f),
        onPrimaryContainer = accent.color,
        secondary = accent.color,
        secondaryContainer = accent.color.copy(alpha = 0.16f),
        onSecondaryContainer = accent.color,
        background = variant.bg,
        onBackground = text,
        surface = variant.bg,
        onSurface = text,
        surfaceVariant = variant.surface,
        onSurfaceVariant = Color(0xFF9AA3B2),
        surfaceContainerLowest = variant.bg,
        surfaceContainerLow = variant.surface,
        surfaceContainer = variant.surface,
        surfaceContainerHigh = variant.surfaceHigh,
        surfaceContainerHighest = variant.surfaceHigh,
        outline = Color(0xFF2E333D),
        outlineVariant = Color(0xFF232832),
        error = Color(0xFFFF7A7A),
    )
    val extra = TColors(
        border = Color(0xFF2A2F38), divider = Color(0xFF232832), muted = Color(0xFF9AA3B2), faint = Color(0xFF8A93A3),
        onAccent = Color(0xFF0B1214), reminder = Color(0xFFFFC266), danger = Color(0xFFFF7A7A),
        sheet = Color(
            red = (variant.bg.red + variant.surface.red) / 2, green = (variant.bg.green + variant.surface.green) / 2,
            blue = (variant.bg.blue + variant.surface.blue) / 2,
        ),
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp),
    )
    CompositionLocalProvider(LocalTColors provides extra) {
        MaterialTheme(colorScheme = scheme, typography = Typo, shapes = shapes) {
            // textul fara culoare explicita mosteneste culoarea temei (altfel e negru)
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
