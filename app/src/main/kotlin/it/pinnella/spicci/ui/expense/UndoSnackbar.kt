package it.pinnella.spicci.ui.expense

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.spicciColors
import it.pinnella.spicci.R
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** About 10 seconds to undo a deletion (F3), stretched if the phone asks for longer timeouts. */
const val UNDO_WINDOW_MILLIS: Long = 10_000

/**
 * Milliseconds left to undo a deletion made at [deletedAtMillis], with a window of [windowMillis].
 * Zero or less: the deletion is final. A clock moved back (time change) never stretches the window.
 */
fun undoTimeLeft(deletedAtMillis: Long, nowMillis: Long, windowMillis: Long): Long =
    windowMillis - (nowMillis - deletedAtMillis).coerceAtLeast(0)

object UndoTags {
    const val SNACKBAR = "undo_snackbar"
    const val UNDO = "undo_delete"
}

/**
 * Shows "Spesa eliminata · Annulla" for the expense in [recentlyDeleted] while [visible]
 * (a tab is on top: full-screen pages such as New expense hide it, but the time keeps running).
 * Back on a tab within the window, the snackbar returns for the time left. When the window ends
 * the deletion stays; "Annulla" puts the expense back identical.
 */
@Composable
fun UndoDeleteEffect(
    recentlyDeleted: RecentlyDeleted,
    expenses: ExpenseRepository,
    clock: Clock,
    snackbarHostState: SnackbarHostState,
    visible: Boolean,
) {
    val entry by recentlyDeleted.entry.collectAsStateWithLifecycle()
    val accessibility = LocalAccessibilityManager.current
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.expense_deleted)
    val undoLabel = stringResource(R.string.expense_deleted_undo)
    val restoreFailed = stringResource(R.string.expense_restore_failed)

    val window = accessibility?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = UNDO_WINDOW_MILLIS,
        containsIcons = false,
        containsText = true,
        containsControls = true,
    ) ?: UNDO_WINDOW_MILLIS
    // The same window decides when a deleted expense stops counting for category and method deletion.
    SideEffect { recentlyDeleted.windowMillis = window }

    LaunchedEffect(entry, visible) {
        val current = entry ?: return@LaunchedEffect
        if (!visible) return@LaunchedEffect
        val left = undoTimeLeft(current.deletedAtMillis, nowMillis = clock.millis(), windowMillis = window)
        if (left <= 0) {
            recentlyDeleted.forget(current)
            return@LaunchedEffect
        }
        val result = withTimeoutOrNull(left) {
            snackbarHostState.showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) {
            val toRestore = recentlyDeleted.take(current) ?: return@LaunchedEffect
            // Outside this effect, started at once and not cancellable: the entry is already taken, so the
            // restore must finish even if the effect restarts or the activity is recreated.
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    withContext(NonCancellable) { expenses.restore(toRestore.expense) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar(restoreFailed)
                }
            }
        } else {
            recentlyDeleted.forget(current)
        }
    }
}

/** Snackbar of the mockup home-spesa-eliminata.html, coloured with the inverse roles of the theme. */
@Composable
fun UndoSnackbar(data: SnackbarData) {
    val action = data.visuals.actionLabel
    Snackbar(
        action = action?.let { label ->
            {
                TextButton(
                    onClick = { data.performAction() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.spicciColors.inverseAccent),
                    modifier = Modifier.testTag(UndoTags.UNDO),
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        },
        shape = RoundedCornerShape(Radius.sm),
        containerColor = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = Modifier.testTag(UndoTags.SNACKBAR),
    ) {
        Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
    }
}
