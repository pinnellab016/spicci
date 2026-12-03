package it.pinnella.spicci.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Values copied from docs/design/tokens.json. Change them there first, then here.

internal val LightColors = lightColorScheme(
    primary = Color(0xFF445E91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E2FF),
    onPrimaryContainer = Color(0xFF2B4678),
    secondary = Color(0xFF575E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE2F9),
    onSecondaryContainer = Color(0xFF3F4759),
    tertiary = Color(0xFF00655C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF73EEDD),
    onTertiaryContainer = Color(0xFF00332D),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF1A1B20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF1A1B20),
    surfaceVariant = Color(0xFFE2E2E9),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceTint = Color(0xFF445E91),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF4),
    surfaceContainerHigh = Color(0xFFE8E7EE),
    surfaceContainerHighest = Color(0xFFE2E2E9),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    inverseSurface = Color(0xFF2F3036),
    inverseOnSurface = Color(0xFFF0F0F7),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF102F60),
    primaryContainer = Color(0xFF2B4678),
    onPrimaryContainer = Color(0xFFD8E2FF),
    secondary = Color(0xFFBFC6DC),
    onSecondary = Color(0xFF293041),
    secondaryContainer = Color(0xFF3F4759),
    onSecondaryContainer = Color(0xFFDBE2F9),
    tertiary = Color(0xFF69E5D5),
    onTertiary = Color(0xFF002E29),
    tertiaryContainer = Color(0xFF005049),
    onTertiaryContainer = Color(0xFF7CF7E6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF33353A),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceTint = Color(0xFFADC6FF),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF1A1B20),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474F),
    inverseSurface = Color(0xFFE2E2E9),
    inverseOnSurface = Color(0xFF2F3036),
)

/** App colours that Material 3 has no role for: the "+" accent, the snackbar action and the ten category colours. */
data class SpicciColors(
    val accent: Color,
    val onAccent: Color,
    /** Turquoise action ("Annulla") on inverseSurface: readable on the snackbar of each theme. */
    val inverseAccent: Color,
    /** Index 0..9, in this order: lampone, mattone, ambra, oliva, verde, petrolio, azzurro, blu, indaco, prugna. */
    val categories: List<Color>,
    val onCategory: Color,
)

internal val LightSpicciColors = SpicciColors(
    // "+" in deep powder blue with a light "+" (M8, chosen by the user instead of the bright turquoise).
    accent = Color(0xFF2B4678),
    onAccent = Color(0xFFD8E2FF),
    inverseAccent = Color(0xFF69E5D5),
    categories = listOf(
        Color(0xFF9A4059),
        Color(0xFF9B4429),
        Color(0xFF87520F),
        Color(0xFF4F6619),
        Color(0xFF006C42),
        Color(0xFF006A6A),
        Color(0xFF1D6485),
        Color(0xFF305DA8),
        Color(0xFF5355A9),
        Color(0xFF824790),
    ),
    onCategory = Color(0xFFFFFFFF),
)

internal val DarkSpicciColors = SpicciColors(
    // The light theme's colours swapped: light powder blue with a deep blue "+".
    accent = Color(0xFFD8E2FF),
    onAccent = Color(0xFF001A41),
    inverseAccent = Color(0xFF00655C),
    categories = listOf(
        Color(0xFFFBB3C2),
        Color(0xFFFFB49F),
        Color(0xFFFFB86F),
        Color(0xFFB1D26C),
        Color(0xFF77DBA1),
        Color(0xFF4DDADA),
        Color(0xFF7BD1FF),
        Color(0xFFADC7FF),
        Color(0xFFC0C1FF),
        Color(0xFFF0B0F9),
    ),
    onCategory = Color(0xFF111318),
)
