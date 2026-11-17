package it.pinnella.spicci.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.components.EmptyTab

@Composable
fun SettingsScreen() {
    EmptyTab(stringResource(R.string.settings_empty))
}
