package it.pinnella.spicci.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalSpicciColors = staticCompositionLocalOf { LightSpicciColors }

/** Light or dark following the system, with the fixed palette of docs/design (no dynamic colour). */
@Composable
fun SpicciTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSpicciColors provides if (darkTheme) DarkSpicciColors else LightSpicciColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = SpicciTypography,
            shapes = SpicciShapes,
            content = content,
        )
    }
}

/** Accent and category colours of the current theme. */
val MaterialTheme.spicciColors: SpicciColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSpicciColors.current
