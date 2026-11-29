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
import androidx.compose.foundation.shape.CircleShape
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
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBudget: () -> Unit, onBackup: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    SettingsContent(state = state, onBudget = onBudget, onBackup = onBackup)
}

/**
 * Rows "Budget mensile" and "Backup" of impostazioni.html (the backup row is the fourth there).
 * Categories, payment methods and information arrive in M5.
 */
@Composable
fun SettingsContent(state: SettingsUiState, onBudget: () -> Unit, onBackup: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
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
        }
    }
}

@Composable
private fun SettingsRow(
    icon: Int,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** F17: told with text and icon, never by colour alone. */
    warning: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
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
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
