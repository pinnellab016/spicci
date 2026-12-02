package it.pinnella.spicci.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far the finger must travel sideways to change month, in dp. */
const val MIN_SWIPE_DP = 72

/** A faster flick changes month even over a shorter distance, in dp per second... */
private const val FLING_DP_PER_SECOND = 700

/** ...but never over less than this, so a twitch of the finger does not change month, in dp. */
private const val MIN_FLING_DP = 32

/** A month that does not arrive within this time is given up: the content comes back, in milliseconds. */
private const val MONTH_WAIT_MS = 900L

/**
 * Swipe between months (Home, Report Categorie and Andamento): the content under the month selector follows the
 * finger and fades out as it is dragged. A finger moving to the right goes to the previous month, to the left to
 * the next one, never past the current month: there the content resists and comes back. Let go past
 * [MIN_SWIPE_DP] (or with a flick) and the content leaves, the month changes, and the new month comes in from the
 * other side; let go before and it springs back. The arrows of the selector do not use this: they slide the content
 * ([MonthTransition]). Show the state with [monthSwipe] on the area that takes the finger and [MonthTransition]
 * on the content that moves.
 */
@Stable
class MonthSwipeState internal constructor(
    private val scope: CoroutineScope,
    private val density: Density,
) {
    /** Where the content is, from its place: positive to the right (towards the previous month). */
    var offsetPx by mutableFloatStateOf(0f)
        private set
    internal var widthPx by mutableFloatStateOf(0f)

    internal var canGoForward: Boolean = false
    internal var onPrevious: () -> Unit = {}
    internal var onNext: () -> Unit = {}

    /** True from the moment the swipe changes the month until the new month is shown: no slide of its own then. */
    internal var instantSwitch: Boolean = false
        private set

    private var pendingDirection = 0
    private var busy = false
    private var job: Job? = null

    /** The content is fully transparent at half the width of the screen. */
    private val half: Float get() = (if (widthPx > 0f) widthPx else DEFAULT_WIDTH_PX) / 2f

    /** 1 at rest, 0 at half the width. */
    val alpha: Float get() = (1f - abs(offsetPx) / half).coerceIn(0f, 1f)

    internal fun drag(delta: Float) {
        if (busy) return
        job?.cancel()
        job = null
        val moved = offsetPx + delta
        // Past the current month there is nothing to see: the content gives a little, and comes back.
        val resisted = !canGoForward && (moved < 0f || offsetPx < 0f)
        offsetPx = (if (resisted) offsetPx + delta * RESISTANCE else moved).coerceIn(-half, half)
    }

    internal fun release(velocity: Float) {
        if (busy) return
        val direction = sign(offsetPx).toInt()
        val threshold = with(density) { MIN_SWIPE_DP.dp.toPx() }
        val flick = with(density) { FLING_DP_PER_SECOND.dp.toPx() }
        val flungFarEnough = abs(offsetPx) >= with(density) { MIN_FLING_DP.dp.toPx() }
        val flung = flungFarEnough && abs(velocity) >= flick && sign(velocity).toInt() == direction
        val allowed = direction > 0 || (direction < 0 && canGoForward)
        if (direction == 0 || !allowed || !(abs(offsetPx) >= threshold || flung)) {
            job?.cancel()
            job = scope.launch { moveTo(0f, 180) }
            return
        }
        busy = true
        job?.cancel()
        job = scope.launch {
            moveTo(direction * half, 120)
            instantSwitch = true
            pendingDirection = direction
            if (direction > 0) onPrevious() else onNext()
            // The new month arrives from the database: [monthShown] takes over. If it never does, come back.
            delay(MONTH_WAIT_MS)
            pendingDirection = 0
            instantSwitch = false
            moveTo(0f, 150)
            busy = false
        }
    }

    /** Called when the content shows another month: after a swipe, the new one comes in from the other side. */
    internal fun monthShown() {
        if (pendingDirection == 0) return
        val direction = pendingDirection
        pendingDirection = 0
        instantSwitch = false
        job?.cancel()
        job = scope.launch {
            offsetPx = -direction * half
            moveTo(0f, 220)
            busy = false
        }
    }

    private suspend fun moveTo(target: Float, millis: Int) {
        animate(offsetPx, target, animationSpec = tween(millis)) { value, _ -> offsetPx = value }
    }

    private companion object {
        const val DEFAULT_WIDTH_PX = 1080f
        const val RESISTANCE = 0.25f
    }
}

@Composable
fun rememberMonthSwipe(canGoForward: Boolean, onPrevious: () -> Unit, onNext: () -> Unit): MonthSwipeState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val state = remember(density) { MonthSwipeState(scope, density) }
    state.canGoForward = canGoForward
    state.onPrevious = onPrevious
    state.onNext = onNext
    return state
}

/**
 * The area that takes the finger. A vertical scroll or a tap on a child is not touched: the drag counts only when
 * it starts as a horizontal one.
 */
@Composable
fun Modifier.monthSwipe(state: MonthSwipeState): Modifier {
    val draggable = rememberDraggableState { state.drag(it) }
    return onSizeChanged { state.widthPx = it.width.toFloat() }
        .draggable(draggable, Orientation.Horizontal, onDragStopped = { state.release(it) })
}
