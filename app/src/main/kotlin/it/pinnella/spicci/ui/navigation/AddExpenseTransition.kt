package it.pinnella.spicci.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.spicciColors
import kotlin.math.min
import kotlin.math.pow

/**
 * M8, chosen by the user on previews: the + button itself grows, along the diagonal, to the whole page; New expense
 * sits inside it and grows with it, appearing with a fade from half of the way. Closing runs the same path backwards.
 * Short on purpose: adding an expense stays the fastest action of the app.
 */
internal object AddExpenseTransition {
    const val DURATION_MS = 400

    /** Share of the way after which the page starts to appear over the blue. */
    const val FADE_START = 0.5f

    /** The + sign of the button disappears in the first quarter. */
    private const val PLUS_FADE_END = 0.25f

    /**
     * Navigation only keeps both pages for the length of the reveal: the page below stays as it is (its exit is a
     * 1 ms fade at the end, KeepUntilTransitionsFinished is internal) and [AddExpenseReveal] draws the movement.
     */
    fun transition(): ContentTransform =
        EnterTransition.None togetherWith fadeOut(tween(durationMillis = 1, delayMillis = DURATION_MS))

    /** Slow at both ends, fast in the middle. */
    fun ease(t: Float): Float = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

    /** How visible the page is at [progress] of the way. */
    fun pageAlpha(progress: Float): Float = ((progress - FADE_START) / (1f - FADE_START)).coerceIn(0f, 1f)

    fun plusAlpha(progress: Float): Float = (1f - progress / PLUS_FADE_END).coerceIn(0f, 1f)

    /** The growing shape at [progress]: from [button] to the whole page of [page] size. */
    fun shape(button: Rect, page: Size, progress: Float): Rect {
        val e = ease(progress)
        return Rect(
            left = button.left * (1f - e),
            top = button.top * (1f - e),
            right = button.right + (page.width - button.right) * e,
            bottom = button.bottom + (page.height - button.bottom) * e,
        )
    }
}

/**
 * Wraps New expense in the reveal. [button] is the + button in root coordinates; when it is not known (for example
 * after the app is restored straight onto New expense) the shape starts from the bottom right corner.
 */
@Composable
internal fun AddExpenseReveal(button: Rect?, content: @Composable () -> Unit) {
    val transition = LocalNavAnimatedContentScope.current.transition
    val progressState = transition.animateFloat(
        transitionSpec = { tween(AddExpenseTransition.DURATION_MS, easing = LinearEasing) },
        label = "addExpenseReveal",
    ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val accent = MaterialTheme.spicciColors.accent
    val plusTint = ColorFilter.tint(MaterialTheme.spicciColors.onAccent)
    val plus = painterResource(R.drawable.ic_add)

    /** The + button inside this page; the bottom right corner when unknown. */
    fun Density.start(size: Size): Rect = button?.translate(-origin) ?: run {
        val side = 56.dp.toPx()
        val margin = 16.dp.toPx()
        Rect(Offset(size.width - margin - side, size.height - margin - side), Size(side, side))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .drawBehind {
                val progress = progressState.value
                if (progress >= 1f) return@drawBehind
                val shape = AddExpenseTransition.shape(start(size), size, progress)
                val corner = Radius.md.toPx() * (1f - AddExpenseTransition.ease(progress))
                drawRoundRect(accent, shape.topLeft, shape.size, CornerRadius(corner))
                val plusAlpha = AddExpenseTransition.plusAlpha(progress)
                if (plusAlpha > 0f) {
                    val side = 24.dp.toPx()
                    translate(shape.center.x - side / 2f, shape.center.y - side / 2f) {
                        with(plus) { draw(Size(side, side), alpha = plusAlpha, colorFilter = plusTint) }
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = progressState.value
                    if (progress >= 1f) return@graphicsLayer
                    val shape = AddExpenseTransition.shape(start(size), size, progress)
                    val scale = min(shape.width / size.width, shape.height / size.height).coerceAtLeast(0.01f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = shape.left + (shape.width - size.width * scale) / 2f
                    translationY = shape.top + (shape.height - size.height * scale) / 2f
                    alpha = AddExpenseTransition.pageAlpha(progress)
                    val corner = Radius.md.toPx() * (1f - AddExpenseTransition.ease(progress)) / scale
                    this.shape = RoundedCornerShape(corner)
                    clip = true
                }
                // The page is otherwise transparent: without its own background the blue would show through it.
                .background(MaterialTheme.colorScheme.background),
        ) { content() }
    }
}
