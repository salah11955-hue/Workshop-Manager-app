package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckProviderInstalled = false

@Volatile
var lastFirebaseInitDiagnostic: String = ""
    private set

@Volatile
var lastAppCheckDiagnostic: String = ""
    private set

@Volatile
var lastAppCheckError: String = ""
    private set

@Synchronized
fun ensureFirebaseAppInitialized(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    FirebaseApp.getApps(appContext).firstOrNull()?.let {
        lastFirebaseInitDiagnostic = "already_initialized"
        return it
    }

    val defaultApp = runCatching { FirebaseApp.initializeApp(appContext) }
        .onFailure { err ->
            lastFirebaseInitDiagnostic = "default_init_exception:${err.javaClass.simpleName}:${err.message}"
        }
        .getOrNull()
    if (defaultApp != null) {
        lastFirebaseInitDiagnostic = "default_init_ok"
        return defaultApp
    }

    val options = buildFirebaseOptionsFromStringResources(appContext)
    if (options == null) {
        lastFirebaseInitDiagnostic = "options_null_for_pkg=${appContext.packageName}"
        return null
    }

    return runCatching {
        FirebaseApp.initializeApp(appContext, options).also {
            lastFirebaseInitDiagnostic = "fallback_init_ok"
        }
    }.onFailure { err ->
        lastFirebaseInitDiagnostic = "fallback_init_exception:${err.javaClass.simpleName}:${err.message}"
        Log.e(TAG, "Fallback FirebaseApp.initializeApp(context, options) failed", err)
    }.getOrNull()
}

internal fun buildFirebaseOptionsFromStringResources(context: Context): FirebaseOptions? {
    val candidatePackages = listOf(
        context.packageName,
        BuildConfig.APPLICATION_ID,
        "com.example"
    ).filter { it.isNotBlank() }.distinct()

    fun resolveString(vararg names: String): String {
        for (name in names) {
            for (pkg in candidatePackages) {
                val id = context.resources.getIdentifier(name, "string", pkg)
                if (id != 0) {
                    val value = runCatching { context.getString(id) }.getOrNull()?.trim().orEmpty()
                    if (value.isNotEmpty()) return value
                }
            }
        }
        return ""
    }

    val appId = resolveString("google_app_id", "firebase_fallback_app_id")
    val apiKey = resolveString("google_api_key", "firebase_fallback_api_key")
    if (appId.isBlank() || apiKey.isBlank()) {
        Log.e(
            TAG,
            "Missing Firebase string resources (appId=${appId.isNotBlank()}, apiKey=${apiKey.isNotBlank()}) in packages=$candidatePackages"
        )
        return null
    }

    val builder = FirebaseOptions.Builder()
        .setApplicationId(appId)
        .setApiKey(apiKey)

    resolveString("project_id", "firebase_fallback_project_id")
        .takeIf { it.isNotBlank() }?.let { builder.setProjectId(it) }
    resolveString("gcm_defaultSenderId", "firebase_fallback_gcm_sender_id")
        .takeIf { it.isNotBlank() }?.let { builder.setGcmSenderId(it) }
    resolveString("google_storage_bucket", "firebase_fallback_storage_bucket")
        .takeIf { it.isNotBlank() }?.let { builder.setStorageBucket(it) }
    resolveString("firebase_database_url")
        .takeIf { it.isNotBlank() }?.let { builder.setDatabaseUrl(it) }

    return builder.build()
}

private fun resolveRecaptchaSiteKey(context: Context): String {
    val candidatePackages = listOf(
        context.packageName,
        BuildConfig.APPLICATION_ID,
        "com.example"
    ).filter { it.isNotBlank() }.distinct()
    for (pkg in candidatePackages) {
        val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", pkg)
        if (resId != 0) {
            val value = runCatching { context.getString(resId) }.getOrNull()?.trim().orEmpty()
            if (value.isNotEmpty()) return value
        }
    }
    return runCatching { context.getString(R.string.recaptcha_site_key) }.getOrNull()?.trim().orEmpty()
}

@Synchronized
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext ?: context
        val firebaseApp = ensureFirebaseAppInitialized(appContext)
        if (firebaseApp == null) {
            lastAppCheckDiagnostic = "firebase_app_null"
            Log.e(TAG, "FirebaseApp could not be initialized ($lastFirebaseInitDiagnostic); skipping App Check setup.")
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val persistenceKey = firebaseApp.persistenceKey
            val prefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit ensures secret is persisted before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                lastAppCheckDiagnostic = "debug_intent_token"
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                val existingSecret = prefs.getString(DEBUG_SECRET_KEY, null)
                lastAppCheckDiagnostic = if (!existingSecret.isNullOrBlank()) {
                    "debug_stored_token"
                } else {
                    "debug_no_token"
                }
                if (!appCheckProviderInstalled) {
                    Log.w(TAG, "No debug token found in Intent extra ($lastAppCheckDiagnostic).")
                }
            }

            if (!appCheckProviderInstalled || !debugToken.isNullOrEmpty()) {
                FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckProviderInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else if (!appCheckProviderInstalled) {
            val siteKey = resolveRecaptchaSiteKey(appContext)
            if (siteKey.isNotBlank()) {
                FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                appCheckProviderInstalled = true
                lastAppCheckDiagnostic = "recaptcha_installed"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                lastAppCheckDiagnostic = "recaptcha_key_missing"
                Log.e(TAG, "recaptcha_site_key string resource is blank or not found.")
            }
        }
    } catch (e: Exception) {
        lastAppCheckDiagnostic = "appcheck_init_exception:${e.javaClass.simpleName}"
        lastAppCheckError = e.message.orEmpty()
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

suspend fun preflightAppCheckToken(
    context: Context,
    forceRefresh: Boolean = false
): Result<String> {
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseAppInitialized(appContext)
        ?: return Result.failure(IllegalStateException("FirebaseApp is not initialized ($lastFirebaseInitDiagnostic)"))
    if (!appCheckProviderInstalled) {
        configureAppCheck(appContext, null)
    }
    return suspendCancellableCoroutine { continuation ->
        val task = FirebaseAppCheck.getInstance(firebaseApp).getAppCheckToken(forceRefresh)
        task.addOnCompleteListener { completed ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (completed.isSuccessful) {
                val token = completed.result?.token.orEmpty()
                if (token.isNotBlank()) {
                    lastAppCheckError = ""
                    continuation.resume(Result.success(token))
                } else {
                    val err = IllegalStateException("App Check returned an empty token.")
                    lastAppCheckError = err.message.orEmpty()
                    continuation.resume(Result.failure(err))
                }
            } else {
                val err = completed.exception ?: IllegalStateException("App Check token retrieval failed.")
                lastAppCheckError = "${err.javaClass.simpleName}:${err.message.orEmpty()}"
                Log.w(TAG, "App Check token preflight (forceRefresh=$forceRefresh) failed", err)
                continuation.resume(Result.failure(err))
            }
        }
    }
}

