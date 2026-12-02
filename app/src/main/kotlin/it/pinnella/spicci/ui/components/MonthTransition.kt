package it.pinnella.spicci.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import java.time.YearMonth

/** Duration of the change of month, in milliseconds. */
const val MONTH_TRANSITION_MS = 250

/**
 * The part of a screen that belongs to one month (budget card and list, report body). With the arrows of the month
 * selector, the old month slides out and fades while the new one slides in from the side it lies on, a later month
 * from the right and an earlier one from the left. With a swipe ([swipe]) the content follows the finger instead
 * (see [MonthSwipeState]) and the month changes without a slide of its own.
 *
 * Only a change of month animates: new data for the same month just replaces the content. The exiting content keeps
 * the data of its own month, so it never flashes empty. With the animations turned off on the phone the arrows
 * change the month at once.
 */
@Composable
fun <T> MonthTransition(
    state: T,
    monthOf: (T) -> YearMonth,
    modifier: Modifier = Modifier,
    swipe: MonthSwipeState? = null,
    content: @Composable (T) -> Unit,
) {
    if (swipe != null) {
        LaunchedEffect(monthOf(state)) { swipe.monthShown() }
    }
    AnimatedContent(
        targetState = state,
        modifier = modifier
            .clipToBounds()
            .then(
                if (swipe == null) Modifier else Modifier.graphicsLayer {
                    translationX = swipe.offsetPx
                    alpha = swipe.alpha
                },
            ),
        contentKey = monthOf,
        transitionSpec = {
            if (swipe?.instantSwitch == true) {
                ContentTransform(EnterTransition.None, ExitTransition.None)
            } else {
                val forward = monthOf(targetState) > monthOf(initialState)
                val sign = if (forward) 1 else -1
                val enter = slideInHorizontally(tween(MONTH_TRANSITION_MS)) { width -> sign * width / 4 } +
                    fadeIn(tween(MONTH_TRANSITION_MS))
                val exit = slideOutHorizontally(tween(MONTH_TRANSITION_MS)) { width -> -sign * width / 4 } +
                    fadeOut(tween(MONTH_TRANSITION_MS))
                ContentTransform(enter, exit, sizeTransform = null)
            }
        },
        label = "month",
    ) { shown -> content(shown) }
}
