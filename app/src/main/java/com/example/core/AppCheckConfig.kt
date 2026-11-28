package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// Firebase SDK & AI Studio harness contract keys — do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private const val META_PREFS_NAME = "minesaf_appcheck_meta"
private const val KEY_HAS_REGISTERED_DEBUG_TOKEN = "has_registered_debug_token"

/**
 * Configures Firebase App Check before Compose UI, ViewModels, or Firebase operations start.
 *
 * - In AI Studio debug/emulator preview runs where `FIREBASE_APPCHECK_DEBUG_TOKEN` is delivered
 *   via Intent extra (or already persisted from an earlier harness launch), persists the token
 *   synchronously with commit() and installs DebugAppCheckProviderFactory.
 * - In sideloaded debug APKs on personal devices (where no registered debug token is supplied)
 *   and in release builds, falls back cleanly to RecaptchaAppCheckProviderFactory using the
 *   provisioned `recaptcha_site_key` instead of generating an unregistered random debug UUID
 *   that would cause "Firebase App Check token is invalid" errors.
 */
/**
 * Safely ensures FirebaseApp is initialized without throwing when google-services.json
 * is absent (for example in external CI builds without Firebase secrets).
 */
fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        val appContext = context.applicationContext ?: context
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            true
        } else {
            FirebaseApp.initializeApp(appContext) != null || FirebaseApp.getApps(appContext).isNotEmpty()
        }
    } catch (t: Throwable) {
        Log.w(TAG, "FirebaseApp unavailable in this build: ${t.message}")
        false
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (!isFirebaseInitialized(context)) {
            Log.w(TAG, "FirebaseApp not initialized; skipping App Check configuration.")
            return
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()

            if (!intentDebugToken.isNullOrEmpty()) {
                // CRITICAL: MUST use commit() synchronously before DebugAppCheckProviderFactory reads it.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_HAS_REGISTERED_DEBUG_TOKEN, true)
                    .commit()
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret configured from launch Intent; DebugAppCheckProviderFactory installed.")
                return
            }

            val existingStoredToken = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim()
            val hasRegisteredDebugToken = metaPrefs.getBoolean(KEY_HAS_REGISTERED_DEBUG_TOKEN, false)
            if (hasRegisteredDebugToken && !existingStoredToken.isNullOrEmpty()) {
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Reusing persisted registered App Check debug token; DebugAppCheckProviderFactory installed.")
                return
            }

            // No registered debug token in Intent or persisted harness prefs (e.g., direct sideloaded APK).
            // Use the provisioned reCAPTCHA Enterprise site key so requests do not fail with an
            // unregistered random debug UUID ("Firebase App Check token is invalid").
            if (installRecaptchaProviderIfAvailable(context, appCheck)) {
                Log.d(TAG, "Debug build without harness debug token: using RecaptchaAppCheckProviderFactory.")
            } else {
                Log.w(
                    TAG,
                    "No App Check debug token or recaptcha_site_key available; skipping provider installation to avoid invalid token errors."
                )
            }
        } else {
            if (!installRecaptchaProviderIfAvailable(context, appCheck)) {
                Log.w(TAG, "Release build missing recaptcha_site_key; skipping App Check provider installation.")
            }
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check", t)
    }
}

private fun installRecaptchaProviderIfAvailable(
    context: Context,
    appCheck: FirebaseAppCheck
): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return false
    val siteKey = context.getString(resId).trim()
    if (siteKey.isEmpty()) return false
    appCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    return true
}
