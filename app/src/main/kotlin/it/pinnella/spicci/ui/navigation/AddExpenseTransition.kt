package it.pinnella.spicci.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin

/**
 * M8, animation "E" chosen by the user: New expense bursts out of the + button and grows, along the diagonal from
 * the bottom right, to the whole screen; closing it shrinks it back into the button. Short on purpose: adding an
 * expense stays the fastest action of the app.
 */
internal object AddExpenseTransition {
    private const val OPEN_MS = 320
    private const val CLOSE_MS = 240
    private const val FADE_MS = 90
    private const val BUTTON_SCALE = 0.12f

    /** Speeds up towards the end, like the preview: the page "explodes" out of the button. */
    private val Burst = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /**
     * Where the + button is inside the page area, as fractions of it; the bottom right corner when unknown (for
     * example after the app is restored straight onto New expense).
     */
    fun origin(button: Offset?, page: Rect?): TransformOrigin {
        if (button == null || page == null || page.width <= 0f || page.height <= 0f) return TransformOrigin(1f, 1f)
        return TransformOrigin(
            ((button.x - page.left) / page.width).coerceIn(0f, 1f),
            ((button.y - page.top) / page.height).coerceIn(0f, 1f),
        )
    }

    fun open(origin: TransformOrigin): ContentTransform =
        (
            scaleIn(tween(OPEN_MS, easing = Burst), initialScale = BUTTON_SCALE, transformOrigin = origin) +
                fadeIn(tween(FADE_MS))
            ) togetherWith holdUntil(OPEN_MS)

    /** The page below stays as it is while the new one grows over it (KeepUntilTransitionsFinished is internal). */
    private fun holdUntil(millis: Int): ExitTransition = fadeOut(tween(durationMillis = 1, delayMillis = millis))

    fun close(origin: TransformOrigin): ContentTransform =
        EnterTransition.None togetherWith (
            scaleOut(tween(CLOSE_MS), targetScale = BUTTON_SCALE, transformOrigin = origin) +
                fadeOut(tween(FADE_MS, delayMillis = CLOSE_MS - FADE_MS))
            )
}
