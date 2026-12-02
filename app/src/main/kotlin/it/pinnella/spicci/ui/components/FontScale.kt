package it.pinnella.spicci.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Text that has a fixed place to live (the labels of the bottom bar, the month names under the bars of a
 * chart) grows with the phone's font size only up to [max]; beyond it, the words would be cut or overlap.
 * Everything else, and the descriptions read by TalkBack, follows the font size fully.
 */
@Composable
fun LimitedFontScale(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    if (density.fontScale <= max) {
        content()
    } else {
        CompositionLocalProvider(LocalDensity provides Density(density.density, max)) { content() }
    }
}
