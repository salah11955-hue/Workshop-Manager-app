package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.WorkshopSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workshopDataStore: DataStore<Preferences> by preferencesDataStore(name = "workshop_prefs")

class WorkshopPreferences(private val context: Context) {
    private object Keys {
        val WORKSHOP_NAME = stringPreferencesKey("workshop_name")
        val DEVICE_LABEL = stringPreferencesKey("device_label")
        val CURRENCY_LABEL = stringPreferencesKey("currency_label")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<WorkshopSettings> = context.workshopDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        WorkshopSettings(
            workshopName = prefs[Keys.WORKSHOP_NAME] ?: "ورشة الإتقان لصيانة السيارات",
            deviceLabel = prefs[Keys.DEVICE_LABEL] ?: android.os.Build.MODEL.orEmpty().ifBlank { "جهاز الورشة" },
            currencyLabel = prefs[Keys.CURRENCY_LABEL] ?: "ر.س",
            themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM)
        )
    }

    suspend fun updateSettings(settings: WorkshopSettings) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.WORKSHOP_NAME] = settings.workshopName.trim().ifBlank { "ورشة الصيانة" }
            prefs[Keys.DEVICE_LABEL] = settings.deviceLabel.trim().ifBlank { "جهاز الورشة" }
            prefs[Keys.CURRENCY_LABEL] = settings.currencyLabel.trim().ifBlank { "ر.س" }
            prefs[Keys.THEME_MODE] = settings.themeMode.name
        }
    }
}
