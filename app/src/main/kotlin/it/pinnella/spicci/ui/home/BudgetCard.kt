package it.pinnella.spicci.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.MonthSummary
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing

/** Test tags of the budget card, also resource ids for Maestro. */
object BudgetCardTags {
    const val CARD = "budget_card"
    const val RESIDUAL = "budget_residual"
    const val PROGRESS = "budget_progress"
    const val SPENT = "budget_spent"
    const val BUDGET = "budget_amount"
    const val DAYS_LEFT = "budget_days_left"
    const val OVER = "budget_over"
    const val NO_BUDGET = "budget_none"
    const val SET_BUDGET = "set_budget"
}

/** 13 sp texts of the card ("Speso …", "Budget …", the days line), as in home.html. */
private val CardSmallText: TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp)

/**
 * The budget card of the Home (F11): home.html, home-budget-superato.html and, without a budget,
 * home-primo-avvio.html. Red only when over budget, and then always with text and icon too.
 */
@Composable
fun BudgetCard(summary: MonthSummary, onSetBudget: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(Spacing.s5)
            .testTag(BudgetCardTags.CARD),
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (summary.budgetCents != null && summary.residualCents != null) {
            WithBudget(summary, summary.budgetCents, summary.residualCents)
        } else {
            WithoutBudget(summary, onSetBudget)
        }
    }
}

@Composable
private fun WithBudget(summary: MonthSummary, budgetCents: Long, residualCents: Long) {
    val colors = MaterialTheme.colorScheme
    val residualText = formatEuro(residualCents)
    val residualLabel = stringResource(R.string.home_budget_residual)
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { },
    ) {
        Text(text = residualLabel, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        BigAmount(
            text = residualText,
            color = if (summary.overBudget) colors.error else colors.onSurface,
            modifier = Modifier.testTag(BudgetCardTags.RESIDUAL),
        )
    }
    ProgressBar(
        permille = summary.spentPermille ?: 0,
        color = if (summary.overBudget) colors.error else colors.primary,
        description = stringResource(R.string.home_budget_progress, summary.spentPercent ?: 0),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        Text(
            text = stringResource(R.string.home_budget_spent, formatEuro(summary.spentCents)),
            style = CardSmallText,
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .testTag(BudgetCardTags.SPENT),
        )
        Text(
            text = stringResource(R.string.home_budget_amount, formatEuro(budgetCents)),
            style = CardSmallText,
            color = colors.onSurfaceVariant,
            modifier = Modifier.testTag(BudgetCardTags.BUDGET),
        )
    }
    val allowance = summary.dailyAllowanceCents
    val days = summary.remainingDays
    if (summary.overBudget) OverBudgetBadge(overCents = -residualCents)
    // F11: the days left show in the current month even when over budget; only the allowance goes (rule 11).
    if (days != null) {
        val text = if (allowance != null) {
            pluralStringResource(R.plurals.home_budget_days_left, days, days, formatEuro(allowance))
        } else {
            pluralStringResource(R.plurals.home_budget_days_only, days, days)
        }
        DaysLeft(text)
    }
}

@Composable
private fun DaysLeft(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .testTag(BudgetCardTags.DAYS_LEFT)
            .semantics(mergeDescendants = true) { },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(text = text, style = CardSmallText, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WithoutBudget(summary: MonthSummary, onSetBudget: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Rule 4: without a budget the Home still shows what was spent, if anything (or in a past month).
    if (summary.spentCents > 0 || summary.isPast) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { },
        ) {
            Text(
                text = stringResource(R.string.home_spent_of_month),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
            BigAmount(
                text = formatEuro(summary.spentCents),
                color = colors.onSurface,
                modifier = Modifier.testTag(BudgetCardTags.SPENT),
            )
        }
    }
    if (summary.isPast) {
        // A budget can only be set from the current month on: no button here.
        Text(
            text = stringResource(R.string.home_no_budget_past),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.testTag(BudgetCardTags.NO_BUDGET),
        )
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
        modifier = Modifier.testTag(BudgetCardTags.NO_BUDGET),
    ) {
        Text(
            text = stringResource(R.string.home_no_budget_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )
        Text(
            text = stringResource(R.string.home_no_budget_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Button(
            onClick = onSetBudget,
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = Spacing.s6),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            modifier = Modifier.testTag(BudgetCardTags.SET_BUDGET),
        ) {
            Text(text = stringResource(R.string.home_no_budget_action), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The residual (or the spent amount) at display size; it shrinks rather than being cut at large font scales. */
@Composable
private fun BigAmount(text: String, color: Color, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = AmountStyles.display.copy(color = color),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = AmountStyles.display.fontSize),
        modifier = modifier,
    )
}

/** 8 dp bar: the share of the budget spent, full from 100% on. Read aloud as "Speso il N% del budget". */
@Composable
private fun ProgressBar(permille: Int, color: Color, description: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .testTag(BudgetCardTags.PROGRESS)
            .clearAndSetSemantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(permille / 1000f, 0f..1f)
            },
    ) {
        if (permille > 0) {
            Box(
                Modifier
                    .fillMaxWidth(permille / 1000f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
    }
}

/** "Budget superato di X €" with the warning icon: the overrun is never told by colour alone. */
@Composable
private fun OverBudgetBadge(overCents: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.sm))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(BudgetCardTags.OVER)
            .semantics(mergeDescendants = true) { },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.home_budget_over, formatEuro(overCents)),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}
