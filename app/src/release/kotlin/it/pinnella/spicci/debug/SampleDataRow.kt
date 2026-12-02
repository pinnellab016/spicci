package it.pinnella.spicci.debug

import androidx.compose.runtime.Composable
import it.pinnella.spicci.AppContainer

/** The release APK has no "Dati di prova": this twin of the debug row draws nothing. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun SampleDataRow(container: AppContainer) = Unit
