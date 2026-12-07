package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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
        val WORKSHOP_TAGLINE = stringPreferencesKey("workshop_tagline")
        val WORKSHOP_ADDRESS = stringPreferencesKey("workshop_address")
        val WORKSHOP_PRIMARY_PHONE = stringPreferencesKey("workshop_primary_phone")
        val WORKSHOP_SECONDARY_PHONES = stringPreferencesKey("workshop_secondary_phones")
        val WORKSHOP_EMAIL = stringPreferencesKey("workshop_email")
        val DEVICE_LABEL = stringPreferencesKey("device_label")
        val CURRENCY_LABEL = stringPreferencesKey("currency_label")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val DEFAULT_TAX_PERCENT = doublePreferencesKey("default_tax_percent")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val ADMIN_PIN = stringPreferencesKey("admin_pin")
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_PASSWORD = stringPreferencesKey("app_password")
        val ACTIVE_STAFF_UUID = stringPreferencesKey("active_staff_uuid")
        val ACTIVE_STAFF_NAME = stringPreferencesKey("active_staff_name")
    }

    val settingsFlow: Flow<WorkshopSettings> = context.workshopDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val unitStr = prefs[Keys.DISTANCE_UNIT] ?: DistanceUnit.KM.name
        val roleStr = prefs[Keys.ACTIVE_ROLE] ?: UserRole.ADMIN.name
        val legacyPin = prefs[Keys.ADMIN_PIN] ?: ""
        val storedPassword = prefs[Keys.APP_PASSWORD] ?: ""
        WorkshopSettings(
            workshopName = prefs[Keys.WORKSHOP_NAME] ?: "خبراء هونداي وفورد لصيانة السيارات",
            workshopTagline = prefs[Keys.WORKSHOP_TAGLINE] ?: "لصيانة وفحص السيارات بأحدث الأجهزة الإلكترونية",
            workshopAddress = prefs[Keys.WORKSHOP_ADDRESS] ?: "صنعاء - بيت معياد - شارع 45 - قبل مطعم الخطيب",
            workshopPrimaryPhone = prefs[Keys.WORKSHOP_PRIMARY_PHONE] ?: "775008077",
            workshopSecondaryPhones = prefs[Keys.WORKSHOP_SECONDARY_PHONES] ?: "775254589 - 775001082",
            workshopEmail = prefs[Keys.WORKSHOP_EMAIL] ?: "khobara.hy@gmail.com",
            deviceLabel = prefs[Keys.DEVICE_LABEL] ?: android.os.Build.MODEL.orEmpty().ifBlank { "جهاز الورشة" },
            currencyLabel = prefs[Keys.CURRENCY_LABEL] ?: "ر.س",
            themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM),
            distanceUnit = runCatching { DistanceUnit.valueOf(unitStr) }.getOrDefault(DistanceUnit.KM),
            defaultTaxPercent = prefs[Keys.DEFAULT_TAX_PERCENT] ?: 15.0,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L,
            adminPin = legacyPin,
            activeRole = runCatching { UserRole.valueOf(roleStr) }.getOrDefault(UserRole.ADMIN),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appPassword = storedPassword.ifBlank { legacyPin },
            activeStaffUuid = prefs[Keys.ACTIVE_STAFF_UUID] ?: "",
            activeStaffName = prefs[Keys.ACTIVE_STAFF_NAME] ?: ""
        )
    }

    suspend fun updateSettings(settings: WorkshopSettings) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.WORKSHOP_NAME] = settings.workshopName.trim().ifBlank { "ورشة الصيانة" }
            prefs[Keys.WORKSHOP_TAGLINE] = settings.workshopTagline.trim().ifBlank { "لصيانة وفحص السيارات بأحدث الأجهزة الإلكترونية" }
            prefs[Keys.WORKSHOP_ADDRESS] = settings.workshopAddress.trim()
            prefs[Keys.WORKSHOP_PRIMARY_PHONE] = settings.workshopPrimaryPhone.trim()
            prefs[Keys.WORKSHOP_SECONDARY_PHONES] = settings.workshopSecondaryPhones.trim()
            prefs[Keys.WORKSHOP_EMAIL] = settings.workshopEmail.trim()
            prefs[Keys.DEVICE_LABEL] = settings.deviceLabel.trim().ifBlank { "جهاز الورشة" }
            prefs[Keys.CURRENCY_LABEL] = settings.currencyLabel.trim().ifBlank { "ر.س" }
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DISTANCE_UNIT] = settings.distanceUnit.name
            prefs[Keys.DEFAULT_TAX_PERCENT] = settings.defaultTaxPercent.coerceIn(0.0, 100.0)
            prefs[Keys.ADMIN_PIN] = settings.adminPin.trim()
            prefs[Keys.ACTIVE_ROLE] = settings.activeRole.name
        }
    }

    suspend fun updateActiveRole(role: UserRole, staffUuid: String = "", staffName: String = "") {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROLE] = role.name
            prefs[Keys.ACTIVE_STAFF_UUID] = staffUuid
            prefs[Keys.ACTIVE_STAFF_NAME] = staffName
        }
    }

    suspend fun updateAdminPin(pin: String) {
        val clean = pin.trim()
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN] = clean
            prefs[Keys.APP_PASSWORD] = clean
            if (clean.isBlank()) {
                prefs[Keys.APP_LOCK_ENABLED] = false
            }
        }
    }

    suspend fun updateAppLock(enabled: Boolean, newPassword: String) {
        val clean = newPassword.trim()
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.APP_PASSWORD] = clean
            prefs[Keys.ADMIN_PIN] = clean
            prefs[Keys.APP_LOCK_ENABLED] = enabled && clean.isNotBlank()
        }
    }

    suspend fun recordLastSyncTimestamp(timestamp: Long = System.currentTimeMillis()) {
        context.workshopDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp
        }
    }
}
