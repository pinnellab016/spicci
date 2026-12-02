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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A month that does not arrive within this time is given up: the content comes back, in milliseconds. */
private const val MONTH_WAIT_MS = 900L

/** Past this part of the width of the screen, letting go changes month. */
private const val CHANGE_PART = 3

/** A decided flick changes month over a shorter way: at least this fast, in dp per second... */
private const val FLICK_DP_PER_SECOND = 600

/** ...and over at least this part of the width, so a small, unwanted twitch of the finger does not change month. */
private const val FLICK_PART = 6

/** Time to cross a whole page when the finger lets go, in milliseconds (a shorter way takes less). */
private const val PAGE_MS = 300

/**
 * Swipe between months (Home, Report Categorie and Andamento), like turning a page: while the finger drags, the
 * month shown moves aside and the month next to it comes in from the other side, both whole, without any fading.
 * A finger moving to the right brings the previous month, to the left the next one, never past the current month:
 * there the content gives a little and comes back. The month changes if the finger lets go past a third of the width
 * of the screen, or with a quick flick over at least a sixth of it; otherwise the page goes back. The arrows of the selector do not use this:
 * they slide the content ([MonthTransition]). Show the state with [monthSwipe] on the area that takes the finger and
 * [MonthTransition] on the content that moves.
 */
@Stable
class MonthSwipeState internal constructor(
    private val scope: CoroutineScope,
    private val density: Density,
) {
    /** Where the page shown is, from its place: positive to the right (the previous month comes in from the left). */
    var offsetPx by mutableFloatStateOf(0f)
        private set

    /** Width of the area that takes the finger: the distances that change month are parts of it. */
    internal var areaWidthPx by mutableFloatStateOf(0f)

    /** Width of one page (the content that moves): the distance between the month shown and the one next to it. */
    internal var pageWidthPx by mutableFloatStateOf(0f)

    /** The month on screen, kept by [MonthTransition]. */
    internal var month: YearMonth? = null

    /**
     * The month the page was turned from, until the new month is on screen. When the content already shows another
     * month, it sits in its place and the pages next to it are gone.
     */
    internal var turnedFrom by mutableStateOf<YearMonth?>(null)
        private set

    internal var canGoForward: Boolean = false
    internal var onPrevious: () -> Unit = {}
    internal var onNext: () -> Unit = {}

    private var busy = false
    private var job: Job? = null

    private val page: Float get() = if (pageWidthPx > 0f) pageWidthPx else DEFAULT_WIDTH_PX
    private val area: Float get() = if (areaWidthPx > 0f) areaWidthPx else page

    /** True while the page shown is the one the offset belongs to. */
    internal fun movesWith(shown: YearMonth): Boolean = turnedFrom == null || turnedFrom == shown

    internal fun drag(delta: Float) {
        if (busy) return
        job?.cancel()
        job = null
        val moved = offsetPx + delta
        // Past the current month there is nothing to see: the content gives a little, and comes back.
        val resisted = !canGoForward && (moved < 0f || offsetPx < 0f)
        offsetPx = (if (resisted) offsetPx + delta * RESISTANCE else moved).coerceIn(-page, page)
    }

    /** The finger lets go at [velocity] pixels per second (positive to the right). */
    internal fun release(velocity: Float) {
        if (busy) return
        val direction = sign(offsetPx).toInt()
        val allowed = direction > 0 || (direction < 0 && canGoForward)
        val farEnough = abs(offsetPx) >= area / CHANGE_PART
        val flicked = abs(offsetPx) >= area / FLICK_PART &&
            sign(velocity).toInt() == direction &&
            abs(velocity) >= with(density) { FLICK_DP_PER_SECOND.dp.toPx() }
        job?.cancel()
        if (direction == 0 || !allowed || !(farEnough || flicked)) {
            job = scope.launch { moveTo(0f) }
            return
        }
        busy = true
        job = scope.launch {
            moveTo(direction * page)
            turnedFrom = month
            if (direction > 0) onPrevious() else onNext()
            // The new month arrives from the database: [monthShown] takes over. If it never does, come back.
            delay(MONTH_WAIT_MS)
            turnedFrom = null
            moveTo(0f)
            busy = false
        }
    }

    /** Called when the content shows another month: after a turn of the page, the new month is already in place. */
    internal fun monthShown(shown: YearMonth) {
        month = shown
        if (turnedFrom == null || turnedFrom == shown) return
        job?.cancel()
        offsetPx = 0f
        turnedFrom = null
        busy = false
    }

    private suspend fun moveTo(target: Float) {
        val millis = (PAGE_MS * abs(target - offsetPx) / page).roundToInt().coerceIn(80, PAGE_MS)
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
    return onSizeChanged { state.areaWidthPx = it.width.toFloat() }
        .draggable(draggable, Orientation.Horizontal, onDragStopped = { state.release(it) })
}
