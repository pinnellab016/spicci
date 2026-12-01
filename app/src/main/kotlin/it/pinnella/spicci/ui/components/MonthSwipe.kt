package it.pinnella.spicci.ui.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Swipe sideways to move between months (Home, Report Categorie and Andamento): a finger moving to the right
 * goes to the previous month, to the left to the next one, never past the current month ([canGoForward]).
 * The arrows of the month selector stay. A vertical scroll or a tap on a child is not touched: the drag counts
 * only if it started as a horizontal one, and only when it covers at least [MIN_SWIPE_DP].
 */
@Composable
fun Modifier.monthSwipe(canGoForward: Boolean, onPrevious: () -> Unit, onNext: () -> Unit): Modifier {
    val threshold = with(LocalDensity.current) { MIN_SWIPE_DP.dp.toPx() }
    val forward by rememberUpdatedState(canGoForward)
    val previousAction by rememberUpdatedState(onPrevious)
    val nextAction by rememberUpdatedState(onNext)
    return pointerInput(threshold) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragCancel = { total = 0f },
            onDragEnd = {
                if (total >= threshold) previousAction() else if (total <= -threshold && forward) nextAction()
                total = 0f
            },
        ) { _, dragAmount -> total += dragAmount }
    }
}

/** How far the finger must travel sideways, in dp. */
const val MIN_SWIPE_DP = 72
