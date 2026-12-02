package it.pinnella.spicci.debug

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.R
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Debug build only (the release has an empty twin in src/release): loads [SampleData] after a confirmation. */
@Composable
fun SampleDataRow(container: AppContainer) {
    var asking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { asking = true }
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("settings_sample_data"),
    ) {
        Text(stringResource(R.string.debug_sample_data_title), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(
                when (result) {
                    null -> R.string.debug_sample_data_hint
                    1 -> R.string.debug_sample_data_done
                    else -> R.string.debug_sample_data_failed
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text(stringResource(R.string.debug_sample_data_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        scope.launch {
                            val file = SampleData.backup(LocalDate.now(container.clock), container.clock.instant())
                            result = if (container.backupService.import(file)) 1 else 0
                        }
                    },
                ) { Text(stringResource(R.string.debug_sample_data_load)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.debug_sample_data_cancel)) } },
        )
    }
}
