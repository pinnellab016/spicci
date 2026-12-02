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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import java.time.YearMonth

/** Duration of the change of month with the arrows, in milliseconds. */
const val MONTH_TRANSITION_MS = 250

/**
 * The months next to the one shown, read ahead so that a swipe shows the month coming in while the finger drags.
 * [next] is null on the current month. Either may be null while it is read from the database.
 */
data class MonthNeighbors<T>(val previous: T?, val next: T?)

/**
 * The part of a screen that belongs to one month (budget card and list, report body). With the arrows of the month
 * selector, the old month slides out and fades while the new one slides in from the side it lies on, a later month
 * from the right and an earlier one from the left. With a swipe ([swipe]) the content follows the finger like a
 * page, and the month next to it ([neighbors]) comes in from the other side, both whole (see [MonthSwipeState]).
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
    neighbors: MonthNeighbors<T> = MonthNeighbors(null, null),
    content: @Composable (T) -> Unit,
) {
    val month = monthOf(state)
    if (swipe == null) {
        ArrowTransition(state, monthOf, modifier.clipToBounds(), swiped = false, hidden = { null }, content)
        return
    }
    // The month a swipe has just left: it must vanish at once, never show behind the new one.
    val left = remember(swipe) { mutableStateOf<YearMonth?>(null) }
    val turned = swipe.turnedFrom
    if (turned != null && turned != month) left.value = turned
    val shownMonth by rememberUpdatedState(month)
    LaunchedEffect(month) {
        // Changed with the arrows: the month left slides out as usual.
        if (swipe.turnedFrom == null) left.value = null
        swipe.monthShown(month)
    }
    // The pages next to the one shown are built only while the finger moves them into view.
    val side by remember(swipe) { derivedStateOf { sign(swipe.offsetPx) } }
    val moving = swipe.movesWith(month)
    val previous = neighbors.previous?.takeIf { monthOf(it) == month.minusMonths(1) }
    val next = neighbors.next?.takeIf { monthOf(it) == month.plusMonths(1) }
    Box(modifier.onSizeChanged { swipe.pageWidthPx = it.width.toFloat() }) {
        if (moving && side > 0 && previous != null) {
            Page(content, previous) { swipe.offsetPx - size.width }
        }
        if (moving && side < 0 && next != null) {
            Page(content, next) { swipe.offsetPx + size.width }
        }
        ArrowTransition(
            state,
            monthOf,
            Modifier.fillMaxSize().graphicsLayer { translationX = if (swipe.movesWith(month)) swipe.offsetPx else 0f },
            swiped = swipe.turnedFrom != null,
            hidden = { left.value?.takeIf { it != shownMonth } },
            content,
        )
    }
}

private fun sign(value: Float): Int = if (value > 0f) 1 else if (value < 0f) -1 else 0

/** A month next to the one shown, only to be seen while it comes in: the reader of the screen skips it. */
@Composable
private fun <T> Page(content: @Composable (T) -> Unit, state: T, translation: GraphicsLayerScope.() -> Float) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = translation() }
            .clearAndSetSemantics {},
    ) { content(state) }
}

@Composable
private fun <T> ArrowTransition(
    state: T,
    monthOf: (T) -> YearMonth,
    modifier: Modifier,
    swiped: Boolean,
    /** A month that must not be drawn, even while it leaves. */
    hidden: () -> YearMonth?,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        contentKey = monthOf,
        transitionSpec = {
            if (swiped) {
                // The new month is already in place, brought in by the finger: the old one goes at once.
                ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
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
    ) { shown ->
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (monthOf(shown) == hidden()) 0f else 1f }) { content(shown) }
    }
}
