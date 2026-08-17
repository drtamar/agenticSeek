package com.agenticseek.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "agenticseek_settings")

/**
 * Persists the backend address.
 *
 * There is no sensible default: the phone cannot reach the host's localhost,
 * so the user must supply a LAN address such as http://192.168.1.50:7777 on
 * first run.
 */
class SettingsStore(private val context: Context) {

    private val backendUrlKey = stringPreferencesKey("backend_url")

    val backendUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[backendUrlKey].orEmpty()
    }

    suspend fun setBackendUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[backendUrlKey] = normalize(url)
        }
    }

    companion object {
        fun normalize(url: String): String {
            val trimmed = url.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            // Users habitually type a bare host:port; assume http since the
            // backend is served over plain HTTP by default.
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }
    }
}
