package it.pinnella.spicci.ui.report

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.calc.filterChoices
import it.pinnella.spicci.domain.calc.filterGroup
import it.pinnella.spicci.domain.calc.methodIdsFor
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.ui.components.ChoiceChip
import it.pinnella.spicci.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** F26: the filter of the three reports, as its chips show it. */
data class ReportFilterState(
    val filter: PaymentFilter = PaymentFilter.All,
    /** The group chosen in the first row, also when the filter is one of its methods. */
    val group: PaymentGroup? = null,
    /** The second row; empty when the group has nothing to narrow. */
    val methods: List<PaymentMethod> = emptyList(),
) {
    val active: Boolean get() = filter != PaymentFilter.All
}

/** A filter on a method that no longer exists (deleted, or another backup imported) counts as no filter. */
internal fun reportFilterState(filter: PaymentFilter, methods: List<PaymentMethod>): ReportFilterState {
    val group = filterGroup(filter, methods) ?: return ReportFilterState()
    return ReportFilterState(filter, group, filterChoices(group, methods))
}

/** The methods [filter] counts, followed as the user changes them; null (every expense) without reading them. */
internal fun PaymentMethodRepository.observeIdsFor(filter: PaymentFilter): Flow<Set<Long>?> =
    if (filter == PaymentFilter.All) {
        flowOf(null)
    } else {
        observeAll().map { methodIdsFor(reportFilterState(filter, it).filter, it) }.distinctUntilChanged()
    }

/**
 * The chips of F26, report-categorie-filtro.html: everything or one group, then the methods of the group. With a
 * filter on, a line says what is missing; [hidesBudget] where the report also drops the budget (Andamento, Mesi).
 */
@Composable
fun ReportFilter(
    state: ReportFilterState,
    onSelect: (PaymentFilter) -> Unit,
    hidesBudget: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        ChipRow {
            ChoiceChip(
                label = stringResource(R.string.report_filter_all),
                selected = !state.active,
                onClick = { onSelect(PaymentFilter.All) },
                modifier = Modifier.testTag(ReportTags.FILTER_ALL),
            )
            PaymentGroup.entries.forEach { group ->
                ChoiceChip(
                    label = groupLabel(group),
                    selected = group == state.group,
                    onClick = { onSelect(PaymentFilter.Group(group)) },
                    modifier = Modifier.testTag(ReportTags.filterGroup(group)),
                )
            }
        }
        val group = state.group ?: return@Column
        if (state.methods.isNotEmpty()) {
            ChipRow {
                // Two chips say "Tutti": read aloud, this one adds its group.
                val description = stringResource(R.string.report_filter_all_of_group, groupLabel(group))
                ChoiceChip(
                    label = stringResource(R.string.report_filter_all),
                    selected = state.filter is PaymentFilter.Group,
                    onClick = { onSelect(PaymentFilter.Group(group)) },
                    modifier = Modifier
                        .testTag(ReportTags.FILTER_ALL_OF_GROUP)
                        .semantics { contentDescription = description },
                )
                state.methods.forEach { method ->
                    ChoiceChip(
                        label = if (method.type == PaymentMethodType.ElectronicGeneric) {
                            stringResource(R.string.report_filter_unspecified)
                        } else {
                            method.name
                        },
                        selected = state.filter == PaymentFilter.Method(method.id),
                        onClick = { onSelect(PaymentFilter.Method(method.id)) },
                        modifier = Modifier.testTag(ReportTags.filterMethod(method.id)),
                    )
                }
            }
        }
        Text(
            text = stringResource(if (hidesBudget) R.string.report_filter_note_budget else R.string.report_filter_note),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = Spacing.s4)
                .testTag(ReportTags.FILTER_NOTE),
        )
    }
}

@Composable
private fun groupLabel(group: PaymentGroup): String = stringResource(
    when (group) {
        PaymentGroup.Cash -> R.string.payment_group_cash
        PaymentGroup.Electronic -> R.string.report_filter_electronic
    },
)

/** What [state] counts, in words, for Spese di categoria: "Contanti", "Carta", "Elettronico non specificato". */
@Composable
fun filterName(state: ReportFilterState): String? {
    val group = state.group ?: return null
    val method = (state.filter as? PaymentFilter.Method)?.let { filter -> state.methods.firstOrNull { it.id == filter.id } }
    return when {
        // A whole group, or the only method of its group.
        method == null -> groupLabel(group)
        method.type == PaymentMethodType.ElectronicGeneric -> stringResource(R.string.report_filter_electronic_unspecified)
        else -> method.name
    }
}

/** One line of chips, up to the edges of the screen: it scrolls sideways when they do not fit. */
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.s4)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) { content() }
}
