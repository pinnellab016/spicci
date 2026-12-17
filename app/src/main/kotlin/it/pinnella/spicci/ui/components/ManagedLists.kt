package it.pinnella.spicci.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing

/** Test tags of the list pages, also resource ids for Maestro. */
object ManagedListTags {
    const val DIALOG_NAME = "item_dialog_name"
    const val DIALOG_SAVE = "item_dialog_save"
    const val DIALOG_ARCHIVE = "item_dialog_archive"
    const val DIALOG_RESTORE = "item_dialog_restore"
    const val DIALOG_DELETE = "item_dialog_delete"
    const val DIALOG_MESSAGE = "item_dialog_message"
    const val CONFIRM_DELETE = "confirm_delete"
    const val MESSAGE = "list_message"
}

/** A problem shown in the item dialog or on the list page. */
enum class ItemProblem { NameTaken, RestoreNameTaken, HasExpenses, Failed }

/**
 * The small dialog of a subcategory or payment method (docs/SPEC.md, "Gestione di categorie e
 * metodi"): the name to rename it, then Archivia (or Ripristina) and Elimina. Without [onArchive]
 * and [onRestore] it is the dialog of a new item. Elimina shows only when [canDelete]. [options] sit under the name.
 */
@Composable
fun ItemDialog(
    title: String,
    name: String,
    confirmLabel: String,
    message: String?,
    busy: Boolean,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    archived: Boolean = false,
    canDelete: Boolean = false,
    onArchive: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    options: (@Composable () -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    // State-based field: the value-based one never settles inside a dialog under Robolectric.
    val fieldState = rememberTextFieldState(name)
    val currentOnNameChange by rememberUpdatedState(onNameChange)
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect { currentOnNameChange(it) }
    }
    val canConfirm = name.isNotBlank() && !busy
    AlertDialog(
        onDismissRequest = onDismiss,
        // The dialog is a window of its own: test tags must become resource ids here too, for Maestro.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                OutlinedTextField(
                    state = fieldState,
                    label = { Text(stringResource(R.string.list_name)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = message != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    onKeyboardAction = { if (canConfirm) onConfirm() },
                    shape = RoundedCornerShape(Radius.sm),
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .testTag(ManagedListTags.DIALOG_NAME),
                )
                options?.invoke()
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .testTag(ManagedListTags.DIALOG_MESSAGE)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (onArchive != null || onRestore != null || (onDelete != null && canDelete)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                        if (archived && onRestore != null) {
                            TextButton(
                                onClick = onRestore,
                                enabled = !busy,
                                modifier = Modifier.testTag(ManagedListTags.DIALOG_RESTORE),
                            ) { Text(stringResource(R.string.list_restore)) }
                        } else if (!archived && onArchive != null) {
                            TextButton(
                                onClick = onArchive,
                                enabled = !busy,
                                modifier = Modifier.testTag(ManagedListTags.DIALOG_ARCHIVE),
                            ) { Text(stringResource(R.string.list_archive)) }
                        }
                        if (onDelete != null && canDelete) {
                            TextButton(
                                onClick = onDelete,
                                enabled = !busy,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag(ManagedListTags.DIALOG_DELETE),
                            ) { Text(stringResource(R.string.list_delete)) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = canConfirm,
                modifier = Modifier.testTag(ManagedListTags.DIALOG_SAVE),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.list_cancel)) }
        },
    )
}

/** "Eliminare X?" with what it means; deleting cannot be undone, so it is always asked. */
@Composable
fun ConfirmDeleteDialog(name: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.list_delete_confirm_title, name)) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(ManagedListTags.CONFIRM_DELETE),
            ) { Text(stringResource(R.string.list_delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.list_cancel)) }
        },
    )
}

/** "Archiviate" / "Archiviati": the label above the archived items, as in categorie.html. */
@Composable
fun ListSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * An archived item of categorie.html: dashed empty circle, name and note in grey, "Ripristina".
 * Tapping the row opens the item (to rename it, or delete it if it has no expenses).
 */
@Composable
fun ArchivedRow(
    name: String,
    note: String,
    onRestore: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    restoreTag: String = "",
    clickLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = clickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .dashedCircle(colors.outline),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = colors.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRestore, modifier = Modifier.testTag(restoreTag)) {
            Text(stringResource(R.string.list_restore), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The drag handle of categorie.html: two lines, a 44 dp wide target around the icon. */
@Composable
fun DragHandle(modifier: Modifier, iconSize: Dp) {
    Box(modifier.size(width = 44.dp, height = 48.dp), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(R.drawable.ic_drag_handle),
            // The row has "Sposta su" and "Sposta giù": the handle itself is for the finger.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** A dashed circle border of 1 dp, as the archived category of the mockup. */
fun Modifier.dashedCircle(color: Color): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
    )
}

/**
 * "Sposta su" and "Sposta giù" for the item at [index] of a list of [size] (docs/PIANO-TECNICO.md,
 * section 9): the reorder of the drag handle, for screen readers and switch access. [move] gets the
 * target index.
 */
@Composable
fun moveActions(index: Int, size: Int, move: (to: Int) -> Unit): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.list_move_up)
    val down = stringResource(R.string.list_move_down)
    return buildList {
        if (index > 0) add(CustomAccessibilityAction(up) { move(index - 1); true })
        if (index < size - 1) add(CustomAccessibilityAction(down) { move(index + 1); true })
    }
}
