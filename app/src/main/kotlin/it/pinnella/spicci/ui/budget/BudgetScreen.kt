package it.pinnella.spicci.ui.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.ui.components.AmountKeypad
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.formatMonthInSentence
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Test tags, also resource ids for Maestro. */
object BudgetTags {
    const val AMOUNT = "budget_input"
    const val NOTE = "budget_note"
    const val MESSAGE = "budget_message"
    const val SAVE = "save_budget"
}

@Composable
fun BudgetScreen(viewModel: BudgetViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onClose() }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        // Saving writes the month of the moment: at midnight the note must already say the new month.
        val midnight = scope.launch {
            while (true) {
                delay(viewModel.millisUntilTomorrow())
                viewModel.refreshToday()
            }
        }
        onPauseOrDispose { midnight.cancel() }
    }
    BudgetContent(state = state, onKey = viewModel::onKey, onSave = viewModel::save, onBack = onClose)
}

/** budget-mensile.html: the amount, the note on past months, the app keypad and Save. */
@Composable
fun BudgetContent(state: BudgetUiState, onKey: (KeypadKey) -> Unit, onSave: () -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = stringResource(R.string.budget_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.s4, end = Spacing.s4, bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                AmountBlock(state)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = Spacing.s4, vertical = Spacing.s3)
                        .testTag(BudgetTags.NOTE)
                        .semantics(mergeDescendants = true) { },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.budget_note, formatMonthInSentence(state.month)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface,
                    )
                }
            }
            val message = when (state.error) {
                BudgetError.AmountNotPositive -> stringResource(R.string.budget_error_amount)
                BudgetError.SaveFailed -> stringResource(R.string.budget_error_save_failed)
                null -> null
            }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(BudgetTags.MESSAGE)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            AmountKeypad(onKey = onKey, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = onSave,
                enabled = !state.loading && !state.saving,
                shape = RoundedCornerShape(Radius.xl),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(BudgetTags.SAVE),
            ) {
                Text(stringResource(R.string.budget_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun AmountBlock(state: BudgetUiState) {
    val colors = MaterialTheme.colorScheme
    val amountText = state.amount.displayText()
    val description = stringResource(R.string.budget_amount_description, amountText)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Text(
            text = stringResource(R.string.budget_amount_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
        )
        BasicText(
            text = amountText,
            style = AmountStyles.display.copy(
                color = if (state.amount.text.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = AmountStyles.display.fontSize),
            modifier = Modifier
                .testTag(BudgetTags.AMOUNT)
                .semantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                },
        )
    }
}
