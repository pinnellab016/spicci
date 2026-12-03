package it.pinnella.spicci.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.WarningBadge
import it.pinnella.spicci.ui.theme.Spacing

/** Test tags, also resource ids for Maestro. */
object SettingsTags {
    const val BUDGET = "settings_budget"
    const val BACKUP = "settings_backup"
    const val BACKUP_OVERDUE = "settings_backup_overdue"
    const val DELETE_EXPENSES = "settings_delete_expenses"
    const val CATEGORIES = "settings_categories"
    const val PAYMENT_METHODS = "settings_payment_methods"
    const val ABOUT = "settings_about"
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBudget: () -> Unit,
    onBackup: () -> Unit,
    onDeleteExpenses: () -> Unit = {},
    onCategories: () -> Unit = {},
    onPaymentMethods: () -> Unit = {},
    extra: @Composable () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    SettingsContent(
        state = state,
        onBudget = onBudget,
        onBackup = onBackup,
        onDeleteExpenses = onDeleteExpenses,
        onCategories = onCategories,
        onPaymentMethods = onPaymentMethods,
        extra = extra,
    )
}

/** The rows of impostazioni.html: budget, categories, payment methods, backup, then information. */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    onBudget: () -> Unit,
    onBackup: () -> Unit,
    onDeleteExpenses: () -> Unit = {},
    onCategories: () -> Unit = {},
    onPaymentMethods: () -> Unit = {},
    /** Debug builds add a row here ("Dati di prova"); empty in the release. */
    extra: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        SpicciTopBar(title = stringResource(R.string.nav_settings))
        if (state.loaded) {
            SettingsRow(
                icon = R.drawable.ic_cat_wallet,
                title = stringResource(R.string.settings_budget),
                value = state.budgetCents?.let(::formatEuro) ?: stringResource(R.string.settings_budget_not_set),
                onClick = onBudget,
                modifier = Modifier
                    .padding(top = Spacing.s1)
                    .testTag(SettingsTags.BUDGET),
            )
            SettingsRow(
                icon = R.drawable.ic_cat_tag,
                title = stringResource(R.string.settings_categories),
                value = if (state.activeCategories == 0) {
                    stringResource(R.string.settings_categories_none)
                } else {
                    stringResource(
                        R.string.settings_categories_count,
                        pluralStringResource(
                            R.plurals.settings_categories_count_categories,
                            state.activeCategories,
                            state.activeCategories,
                        ),
                        pluralStringResource(
                            R.plurals.settings_categories_count_subcategories,
                            state.activeSubcategories,
                            state.activeSubcategories,
                        ),
                    )
                },
                onClick = onCategories,
                modifier = Modifier.testTag(SettingsTags.CATEGORIES),
            )
            SettingsRow(
                icon = R.drawable.ic_cat_card,
                title = stringResource(R.string.settings_payment_methods),
                value = if (state.paymentMethodNames.isEmpty()) {
                    stringResource(R.string.settings_payment_methods_none)
                } else {
                    state.paymentMethodNames.joinToString(stringResource(R.string.settings_payment_methods_separator))
                },
                onClick = onPaymentMethods,
                modifier = Modifier.testTag(SettingsTags.PAYMENT_METHODS),
            )
            val days = state.backup.daysSinceExport
            SettingsRow(
                icon = R.drawable.ic_download,
                title = stringResource(R.string.settings_backup),
                value = when (days) {
                    null -> stringResource(R.string.settings_backup_never)
                    0L -> stringResource(R.string.settings_backup_today)
                    1L -> stringResource(R.string.settings_backup_yesterday)
                    else -> pluralStringResource(
                        R.plurals.settings_backup_days,
                        days.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        days,
                    )
                },
                onClick = onBackup,
                modifier = Modifier.testTag(SettingsTags.BACKUP),
                warning = if (state.backup.overdue) stringResource(R.string.settings_backup_overdue) else null,
            )
            SettingsRow(
                icon = R.drawable.ic_delete,
                title = stringResource(R.string.settings_delete_expenses),
                value = stringResource(R.string.settings_delete_expenses_value),
                onClick = onDeleteExpenses,
                modifier = Modifier.testTag(SettingsTags.DELETE_EXPENSES),
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = Spacing.s4, vertical = Spacing.s2),
            )
            // Not a button: no page of its own (docs/SPEC.md, "Impostazioni").
            SettingsRow(
                icon = R.drawable.ic_info,
                title = stringResource(R.string.settings_about),
                value = stringResource(R.string.settings_about_text, state.appVersion),
                onClick = null,
                modifier = Modifier.testTag(SettingsTags.ABOUT),
            )
            extra()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: Int,
    title: String,
    value: String,
    /** Null: an information row, not a button, without the arrow. */
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** F17: told with text and icon, never by colour alone. */
    warning: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            )
            .padding(horizontal = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.s2),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (warning != null) {
                WarningBadge(
                    text = warning,
                    modifier = Modifier
                        .padding(top = Spacing.s1)
                        .testTag(SettingsTags.BACKUP_OVERDUE),
                )
            }
        }
        if (onClick != null) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
