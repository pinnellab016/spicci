package it.pinnella.spicci.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.theme.Radius

/** Test tags of the shared pieces, also resource ids for Maestro. */
object ChipTags {
    const val NAME_FIELD = "name_dialog_field"
    const val NAME_CONFIRM = "name_dialog_confirm"
}

/**
 * Subcategory chip of the mockups: 32 dp, 8 dp corners; selected is filled with
 * secondary-container, unselected is outlined.
 */
@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(Radius.sm),
        colors = FilterChipDefaults.filterChipColors(
            labelColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.secondaryContainer,
            selectedLabelColor = colors.onSecondaryContainer,
            selectedTrailingIconColor = colors.onSecondaryContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outline,
            selectedBorderColor = colors.secondaryContainer,
            borderWidth = 1.dp,
            selectedBorderWidth = 0.dp,
        ),
        modifier = modifier,
    )
}

/** Outlined chip with an icon in front: date, payment method, "Aggiungi". */
@Composable
fun IconChip(
    label: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = {
            Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
        },
        shape = RoundedCornerShape(Radius.sm),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = AssistChipDefaults.assistChipColors(
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = if (description == null) modifier else modifier.semantics { contentDescription = description },
    )
}

/**
 * Asks for a subcategory name with the phone keyboard. [error] is shown under the field;
 * the confirm button stays off while the name is blank or [busy].
 */
@Composable
fun SubcategoryNameDialog(
    name: String,
    error: String?,
    busy: Boolean,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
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
        title = { Text(stringResource(R.string.subcategory_dialog_title)) },
        text = {
            OutlinedTextField(
                state = fieldState,
                label = { Text(stringResource(R.string.subcategory_dialog_name)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { if (canConfirm) onConfirm() },
                shape = RoundedCornerShape(Radius.sm),
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .testTag(ChipTags.NAME_FIELD),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = canConfirm,
                modifier = Modifier.testTag(ChipTags.NAME_CONFIRM),
            ) { Text(stringResource(R.string.subcategory_dialog_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.subcategory_dialog_cancel)) }
        },
    )
}
