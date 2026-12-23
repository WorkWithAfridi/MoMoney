package com.workwithafridi.momoney.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toPath

/**
 * Creates the app's single Preferences DataStore. Create exactly one per process and file
 * (DataStore forbids multiple instances on one file); the composition root owns it.
 * A corrupt file resets to defaults: it only holds session and UI preferences, never money.
 */
fun createAppDataStore(path: String, scope: CoroutineScope? = null): DataStore<Preferences> =
    if (scope == null) {
        PreferenceDataStoreFactory.createWithPath(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { path.toPath() },
        )
    } else {
        PreferenceDataStoreFactory.createWithPath(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { path.toPath() },
        )
    }

const val APP_DATASTORE_FILE = "momoney.preferences_pb"
