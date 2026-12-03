package it.pinnella.spicci.ui.deletion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.DeletionPeriod
import it.pinnella.spicci.domain.calc.isDeleteAllConfirmed
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/** Test tags, also resource ids for Maestro. */
object DeleteExpensesTags {
    const val MESSAGE = "delete_message"
    const val EMPTY = "delete_empty"
    const val ALL = "delete_all"
    const val CONFIRM = "delete_confirm"
    const val CONFIRM_DELETE = "delete_confirm_delete"
    const val CONFIRM_CANCEL = "delete_confirm_cancel"
    const val CONFIRM_WORD = "delete_confirm_word"
    const val GO_TO_BACKUP = "delete_go_to_backup"
    fun month(month: YearMonth) = "delete_month_$month"
    fun year(year: Int) = "delete_year_$year"
}

@Composable
fun DeleteExpensesScreen(viewModel: DeleteExpensesViewModel, onBackup: () -> Unit, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DeleteExpensesContent(
        state = state,
        onAsk = viewModel::ask,
        onConfirm = viewModel::confirm,
        onCancel = viewModel::cancel,
        onBackup = onBackup,
        onBack = onClose,
    )
}

/** F21: the months and years that have expenses, then the whole archive; a tap asks for confirmation. */
@Composable
fun DeleteExpensesContent(
    state: DeleteExpensesUiState,
    onAsk: (DeletionPeriod) -> Unit,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
    onBackup: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = stringResource(R.string.delete_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.s4),
        ) {
            Text(
                text = stringResource(R.string.delete_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.s4, vertical = Spacing.s1),
            )
            TextButton(
                onClick = onBackup,
                modifier = Modifier
                    .padding(horizontal = Spacing.s2)
                    .heightIn(min = 48.dp)
                    .testTag(DeleteExpensesTags.GO_TO_BACKUP),
            ) { Text(stringResource(R.string.delete_go_to_backup)) }
            state.message?.let { Message(it) }
            if (state.loaded && state.periods.total == 0) {
                Text(
                    text = stringResource(R.string.delete_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Spacing.s4, vertical = Spacing.s6)
                        .testTag(DeleteExpensesTags.EMPTY),
                )
            } else if (state.loaded) {
                SectionTitle(stringResource(R.string.delete_section_months))
                state.periods.months.forEach { row ->
                    PeriodRow(
                        title = formatMonthTitle(row.month),
                        count = row.count,
                        onClick = { onAsk(DeletionPeriod.Month(row.month)) },
                        modifier = Modifier.testTag(DeleteExpensesTags.month(row.month)),
                    )
                }
                SectionTitle(stringResource(R.string.delete_section_years))
                state.periods.years.forEach { row ->
                    PeriodRow(
                        title = row.year.toString(),
                        count = row.count,
                        onClick = { onAsk(DeletionPeriod.Year(row.year)) },
                        modifier = Modifier.testTag(DeleteExpensesTags.year(row.year)),
                    )
                }
                SectionTitle(stringResource(R.string.delete_section_all))
                PeriodRow(
                    title = stringResource(R.string.delete_all_title),
                    count = state.periods.total,
                    onClick = { onAsk(DeletionPeriod.All) },
                    modifier = Modifier.testTag(DeleteExpensesTags.ALL),
                )
            }
        }
    }
    state.pending?.let { ConfirmDialog(it, onConfirm, onCancel) }
}

@Composable
private fun Message(message: DeleteMessage) {
    Text(
        text = when (message) {
            is DeleteMessage.Done -> pluralStringResource(R.plurals.delete_done, message.count, message.count)
            DeleteMessage.Failed -> stringResource(R.string.delete_failed)
        },
        style = MaterialTheme.typography.bodyLarge,
        color = if (message is DeleteMessage.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .padding(horizontal = Spacing.s4, vertical = Spacing.s2)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(DeleteExpensesTags.MESSAGE),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = Spacing.s4, end = Spacing.s4, top = Spacing.s4, bottom = Spacing.s1)
            .semantics { heading() },
    )
}

@Composable
private fun PeriodRow(title: String, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val countText = pluralStringResource(R.plurals.delete_count, count, count)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Column(Modifier.weight(1f).padding(vertical = Spacing.s2)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(countText, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Icon(
            painter = painterResource(R.drawable.ic_delete),
            contentDescription = stringResource(R.string.delete_row_action),
            tint = colors.error,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** The confirmation: what goes, how many, that it cannot be undone and that an export comes first. */
@Composable
private fun ConfirmDialog(pending: PendingDeletion, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    val word = rememberTextFieldState()
    val needsWord = pending.period == DeletionPeriod.All
    val what = when (val period = pending.period) {
        is DeletionPeriod.Month -> stringResource(R.string.delete_what_month, formatMonthTitle(period.month))
        is DeletionPeriod.Year -> stringResource(R.string.delete_what_year, period.year)
        DeletionPeriod.All -> stringResource(R.string.delete_what_all)
    }
    AlertDialog(
        onDismissRequest = onCancel,
        // Dialogs are windows of their own: Maestro needs the test tags as resource ids here too.
        modifier = Modifier
            .semantics { testTagsAsResourceId = true }
            .testTag(DeleteExpensesTags.CONFIRM),
        title = { Text(pluralStringResource(R.plurals.delete_confirm_title, pending.count, pending.count)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s3)) {
                Text(stringResource(R.string.delete_confirm_text, what))
                if (needsWord) {
                    OutlinedTextField(
                        state = word,
                        label = { Text(stringResource(R.string.delete_confirm_word_label, stringResource(R.string.delete_word))) },
                        lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth().testTag(DeleteExpensesTags.CONFIRM_WORD),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(word.text.toString()) },
                enabled = !needsWord || isDeleteAllConfirmed(word.text.toString()),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp).testTag(DeleteExpensesTags.CONFIRM_DELETE),
            ) { Text(stringResource(R.string.delete_confirm_delete), fontWeight = FontWeight.Medium) }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp).testTag(DeleteExpensesTags.CONFIRM_CANCEL)) {
                Text(stringResource(R.string.delete_confirm_cancel))
            }
        },
    )
}
