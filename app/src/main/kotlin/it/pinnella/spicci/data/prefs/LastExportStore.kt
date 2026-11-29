package it.pinnella.spicci.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * F17: moment of the last export, in milliseconds UTC (docs/PIANO-TECNICO.md, section 1).
 * Written only after a file was written in full, or after an import (the file's `exportedAt`).
 */
class LastExportStore(private val dataStore: DataStore<Preferences>) {

    /** Null until the first export or import. An unreadable preferences file counts as "never". */
    val lastExportMillis: Flow<Long?> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[LastExportKey] }

    suspend fun set(epochMillis: Long) {
        dataStore.edit { it[LastExportKey] = epochMillis }
    }

    private companion object {
        val LastExportKey = longPreferencesKey("last_export_at")
    }
}
