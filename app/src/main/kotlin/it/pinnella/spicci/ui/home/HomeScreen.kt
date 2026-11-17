package it.pinnella.spicci.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.components.EmptyTab

@Composable
fun HomeScreen() {
    EmptyTab(stringResource(R.string.home_empty))
}
