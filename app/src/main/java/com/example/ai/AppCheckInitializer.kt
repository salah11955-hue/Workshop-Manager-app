package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckProviderInstalled = false

@Synchronized
fun ensureFirebaseAppInitialized(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    FirebaseApp.getApps(appContext).firstOrNull()?.let { return it }

    val defaultApp = runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()
    if (defaultApp != null) return defaultApp

    val options = buildFirebaseOptionsFromStringResources(appContext) ?: return null
    return runCatching {
        FirebaseApp.initializeApp(appContext, options)
    }.onFailure { err ->
        Log.e(TAG, "Fallback FirebaseApp.initializeApp(context, options) failed", err)
    }.getOrNull()
}

internal fun buildFirebaseOptionsFromStringResources(context: Context): FirebaseOptions? {
    val candidatePackages = listOf(
        context.packageName,
        BuildConfig.APPLICATION_ID,
        "com.example"
    ).filter { it.isNotBlank() }.distinct()

    fun resolveString(name: String): String {
        for (pkg in candidatePackages) {
            val id = context.resources.getIdentifier(name, "string", pkg)
            if (id != 0) {
                val value = runCatching { context.getString(id) }.getOrNull()?.trim().orEmpty()
                if (value.isNotEmpty()) return value
            }
        }
        return ""
    }

    val appId = resolveString("google_app_id")
    val apiKey = resolveString("google_api_key")
    if (appId.isBlank() || apiKey.isBlank()) {
        Log.e(
            TAG,
            "Missing Firebase string resources (google_app_id present=${appId.isNotBlank()}, google_api_key present=${apiKey.isNotBlank()}) in packages=$candidatePackages"
        )
        return null
    }

    val builder = FirebaseOptions.Builder()
        .setApplicationId(appId)
        .setApiKey(apiKey)

    resolveString("project_id").takeIf { it.isNotBlank() }?.let { builder.setProjectId(it) }
    resolveString("gcm_defaultSenderId").takeIf { it.isNotBlank() }?.let { builder.setGcmSenderId(it) }
    resolveString("google_storage_bucket").takeIf { it.isNotBlank() }?.let { builder.setStorageBucket(it) }
    resolveString("firebase_database_url").takeIf { it.isNotBlank() }?.let { builder.setDatabaseUrl(it) }

    return builder.build()
}

@Synchronized
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext ?: context
        val firebaseApp = ensureFirebaseAppInitialized(appContext)
        if (firebaseApp == null) {
            Log.e(TAG, "FirebaseApp could not be initialized; skipping App Check setup.")
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit ensures secret is persisted before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else if (!appCheckProviderInstalled) {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            if (!appCheckProviderInstalled) {
                FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckProviderInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else if (!appCheckProviderInstalled) {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckProviderInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
