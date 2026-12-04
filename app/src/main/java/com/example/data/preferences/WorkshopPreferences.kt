package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.DistanceUnit
import com.example.model.UserRole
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
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val DEFAULT_TAX_PERCENT = doublePreferencesKey("default_tax_percent")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val ADMIN_PIN = stringPreferencesKey("admin_pin")
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
    }

    val settingsFlow: Flow<WorkshopSettings> = context.workshopDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val unitStr = prefs[Keys.DISTANCE_UNIT] ?: DistanceUnit.KM.name
        val roleStr = prefs[Keys.ACTIVE_ROLE] ?: UserRole.ADMIN.name
        WorkshopSettings(
            workshopName = prefs[Keys.WORKSHOP_NAME] ?: "خبراء هونداي وفورد لصيانة السيارات",
            deviceLabel = prefs[Keys.DEVICE_LABEL] ?: android.os.Build.MODEL.orEmpty().ifBlank { "جهاز الورشة" },
            currencyLabel = prefs[Keys.CURRENCY_LABEL] ?: "ر.س",
            themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM),
            distanceUnit = runCatching { DistanceUnit.valueOf(unitStr) }.getOrDefault(DistanceUnit.KM),
            defaultTaxPercent = prefs[Keys.DEFAULT_TAX_PERCENT] ?: 15.0,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L,
            adminPin = prefs[Keys.ADMIN_PIN] ?: "",
            activeRole = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.ADMIN)
        )
    }

    suspend fun updateSettings(settings: WorkshopSettings) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.WORKSHOP_NAME] = settings.workshopName.trim().ifBlank { "ورشة الصيانة" }
            prefs[Keys.DEVICE_LABEL] = settings.deviceLabel.trim().ifBlank { "جهاز الورشة" }
            prefs[Keys.CURRENCY_LABEL] = settings.currencyLabel.trim().ifBlank { "ر.س" }
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DISTANCE_UNIT] = settings.distanceUnit.name
            prefs[Keys.DEFAULT_TAX_PERCENT] = settings.defaultTaxPercent.coerceIn(0.0, 100.0)
            prefs[Keys.ADMIN_PIN] = settings.adminPin.trim()
            prefs[Keys.ACTIVE_ROLE] = settings.activeRole.name
        }
    }

    suspend fun updateActiveRole(role: UserRole) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROLE] = role.name
        }
    }

    suspend fun updateAdminPin(pin: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN] = pin.trim()
        }
    }

    suspend fun recordLastSyncTimestamp(timestamp: Long = System.currentTimeMillis()) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp
        }
    }
}
