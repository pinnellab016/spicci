package it.pinnella.spicci.ui.backup

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.BackupStatus
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.WarningBadge
import it.pinnella.spicci.ui.components.formatLongDate
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing

/** Test tags, also resource ids for Maestro. */
object BackupTags {
    const val LAST_EXPORT = "backup_last_export"
    const val LAST_EXPORT_DATE = "backup_last_export_date"
    const val AGE = "backup_age"
    const val OVERDUE = "backup_overdue"
    const val MESSAGE = "backup_message"
    const val EXPORT = "backup_export"
    const val IMPORT = "backup_import"
    const val CONFIRM = "backup_confirm"
    const val CONFIRM_REPLACE = "backup_confirm_replace"
    const val CONFIRM_CANCEL = "backup_confirm_cancel"
}

/** Type of the exported file, for the system picker. */
const val BACKUP_MIME_TYPE = "application/json"

/**
 * Types offered by the import picker. A backup copied through another app or a cloud drive is not
 * always labelled as JSON, so generic types are offered too: the file is checked anyway.
 */
private val ImportMimeTypes = arrayOf(BACKUP_MIME_TYPE, "application/octet-stream", "text/plain")

@Composable
fun BackupScreen(viewModel: BackupViewModel, onClose: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    // The system file picker: no permission needed, the user chooses where the file goes.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.checkImport(uri)
    }
    BackupContent(
        state = state,
        onExport = {
            try {
                exportLauncher.launch(viewModel.fileName())
            } catch (e: ActivityNotFoundException) {
                viewModel.onFilePickerMissing()
            }
        },
        onImport = {
            try {
                importLauncher.launch(ImportMimeTypes)
            } catch (e: ActivityNotFoundException) {
                viewModel.onFilePickerMissing()
            }
        },
        onConfirmImport = viewModel::confirmImport,
        onCancelImport = viewModel::cancelImport,
        onBack = onClose,
    )
}

/** backup.html, plus the states the mockup does not draw: never exported, 30-day warning, confirmation, outcomes. */
@Composable
fun BackupContent(
    state: BackupUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = stringResource(R.string.backup_title), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1, bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            if (state.loaded) LastExportCard(state.status)
            state.message?.let { MessageBox(it) }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                Button(
                    onClick = onExport,
                    enabled = state.loaded && !state.busy,
                    shape = RoundedCornerShape(Radius.xl),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag(BackupTags.EXPORT),
                ) {
                    ButtonLabel(R.drawable.ic_download, stringResource(R.string.backup_export))
                }
                Text(
                    text = stringResource(R.string.backup_export_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                OutlinedButton(
                    onClick = onImport,
                    enabled = state.loaded && !state.busy,
                    shape = RoundedCornerShape(Radius.xl),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag(BackupTags.IMPORT),
                ) {
                    ButtonLabel(R.drawable.ic_upload, stringResource(R.string.backup_import))
                }
                NoticeBox(
                    icon = R.drawable.ic_warning,
                    text = stringResource(R.string.backup_import_warning),
                    container = colors.errorContainer,
                    content = colors.onErrorContainer,
                )
            }
        }
    }
    state.pendingImport?.let { pending ->
        ConfirmImportDialog(pending, onConfirm = onConfirmImport, onCancel = onCancelImport)
    }
}

@Composable
private fun ButtonLabel(icon: Int, text: String) {
    Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = Spacing.s2),
    )
}

/** "Ultimo export", the date and how long ago, or "Nessun export"; the 30-day warning with text and icon. */
@Composable
private fun LastExportCard(status: BackupStatus) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(colors.surfaceContainerHigh)
            .padding(Spacing.s5)
            .testTag(BackupTags.LAST_EXPORT)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(Spacing.s1),
    ) {
        Text(
            text = stringResource(R.string.backup_last_export),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
        )
        Text(
            text = status.lastExport?.let(::formatLongDate) ?: stringResource(R.string.backup_never),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            modifier = Modifier.testTag(BackupTags.LAST_EXPORT_DATE),
        )
        val days = status.daysSinceExport
        val age = when {
            days == null -> if (status.overdue) null else stringResource(R.string.backup_never_reminder)
            status.overdue -> pluralStringResource(R.plurals.backup_age_days_overdue, days.toQuantity(), days)
            days == 0L -> stringResource(R.string.backup_age_today)
            days == 1L -> stringResource(R.string.backup_age_yesterday)
            else -> pluralStringResource(R.plurals.backup_age_days, days.toQuantity(), days)
        }
        if (age != null) {
            Text(
                text = age,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.testTag(BackupTags.AGE),
            )
        }
        if (status.overdue) {
            WarningBadge(
                text = stringResource(R.string.backup_overdue),
                modifier = Modifier
                    .padding(top = Spacing.s2)
                    .testTag(BackupTags.OVERDUE),
            )
        }
    }
}

/** Outcome of the last action, announced by screen readers. */
@Composable
private fun MessageBox(message: BackupMessage) {
    val colors = MaterialTheme.colorScheme
    val text = when (message) {
        BackupMessage.ExportDone -> stringResource(R.string.backup_export_done)
        BackupMessage.ExportFailed -> stringResource(R.string.backup_export_failed)
        BackupMessage.NotExportable -> stringResource(R.string.backup_not_exportable)
        is BackupMessage.ImportDone ->
            pluralStringResource(R.plurals.backup_import_done, message.expenses, message.expenses)
        BackupMessage.ImportFailed -> stringResource(R.string.backup_import_failed)
        BackupMessage.InvalidFile -> stringResource(R.string.backup_invalid_file)
        BackupMessage.NewerVersion -> stringResource(R.string.backup_newer_version)
        BackupMessage.TooLarge -> stringResource(R.string.backup_too_large)
        BackupMessage.Unreadable -> stringResource(R.string.backup_unreadable)
        BackupMessage.NoFilePicker -> stringResource(R.string.backup_no_file_picker)
    }
    val success = message == BackupMessage.ExportDone || message is BackupMessage.ImportDone
    NoticeBox(
        icon = if (success) R.drawable.ic_check else R.drawable.ic_warning,
        text = text,
        container = if (success) colors.secondaryContainer else colors.errorContainer,
        content = if (success) colors.onSecondaryContainer else colors.onErrorContainer,
        modifier = Modifier
            .testTag(BackupTags.MESSAGE)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The box of backup.html under "Importa da file": icon and text on a tinted background. */
@Composable
private fun NoticeBox(icon: Int, text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(container)
            .padding(horizontal = Spacing.s4, vertical = Spacing.s3)
            .semantics(mergeDescendants = true) { },
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = content,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

/** F16: explicit confirmation, with the day of the backup and its number of expenses. */
@Composable
private fun ConfirmImportDialog(pending: PendingImport, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        // Dialogs are windows of their own: Maestro needs the test tags as resource ids here too.
        modifier = Modifier
            .semantics { testTagsAsResourceId = true }
            .testTag(BackupTags.CONFIRM),
        title = { Text(stringResource(R.string.backup_confirm_title)) },
        text = {
            Text(
                pluralStringResource(
                    R.plurals.backup_confirm_text,
                    pending.expenseCount,
                    pending.expenseCount,
                    formatLongDate(pending.backupDate),
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(BackupTags.CONFIRM_REPLACE),
            ) {
                Text(stringResource(R.string.backup_confirm_replace))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.testTag(BackupTags.CONFIRM_CANCEL)) {
                Text(stringResource(R.string.backup_confirm_cancel))
            }
        },
    )
}

/** Plural quantity of a day count (counts above Int.MAX_VALUE cannot happen in practice). */
private fun Long.toQuantity(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
