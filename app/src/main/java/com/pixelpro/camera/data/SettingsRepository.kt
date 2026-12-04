package com.pixelpro.camera.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pixel_pro_settings")

class SettingsRepository(private val context: Context) {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    val settingsFlow: Flow<Map<String, String>> = context.dataStore.data.map { prefs ->
        val result = HashMap<String, String>(SettingsCatalog.allSettings.size)
        for (item in SettingsCatalog.allSettings) {
            val stored = prefs[stringPreferencesKey(item.key)]
            result[item.key] = stored ?: item.defaultValue
        }
        result
    }

    suspend fun setValue(key: String, value: String) {
        context.dataStore.edit { prefs ->
            prefs[stringPreferencesKey(key)] = value
        }
    }

    suspend fun resetAllToDefaults() {
        context.dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    suspend fun exportConfigJson(): String {
        val current = settingsFlow.first()
        return gson.toJson(current)
    }

    suspend fun importConfigJson(json: String): Int {
        val type = object : TypeToken<Map<String, String>>() {}.type
        val parsed: Map<String, String> = gson.fromJson(json, type) ?: return 0
        var count = 0
        context.dataStore.edit { prefs ->
            for ((k, v) in parsed) {
                prefs[stringPreferencesKey(k)] = v
                count++
            }
        }
        return count
    }
}
