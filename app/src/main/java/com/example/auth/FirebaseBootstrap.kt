package com.example.auth

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

private const val BOOTSTRAP_TAG = "FirebaseBootstrap"
private const val PLACEHOLDER_MARKER = "ciplaceholder"
private const val PLACEHOLDER_PROJECT = "ci-placeholder-project"

/**
 * Ensures FirebaseApp is initialized safely at runtime even when an APK is built on
 * GitHub Actions without a physical local google-services.json (or with a CI placeholder).
 * Priority:
 *  1. Existing valid FirebaseApp from app/google-services.json
 *  2. Runtime BuildConfig environment overrides (FIREBASE_*)
 *  3. Bundled project configuration in res/values/firebase_applet_config.xml
 */
object FirebaseBootstrap {

    @Synchronized
    fun ensureInitialized(context: Context) {
        val appContext = context.applicationContext
        val existingDefault = FirebaseApp.getApps(appContext)
            .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

        if (existingDefault != null && isValidFirebaseApp(existingDefault)) {
            return
        }

        val fallbackOptions = buildFallbackFirebaseOptions(appContext)
        if (fallbackOptions != null) {
            try {
                existingDefault?.delete()
                FirebaseApp.initializeApp(appContext, fallbackOptions)
                Log.i(BOOTSTRAP_TAG, "Initialized FirebaseApp safely from project configuration.")
                return
            } catch (e: Exception) {
                Log.e(BOOTSTRAP_TAG, "Failed to initialize FirebaseApp from fallback options", e)
            }
        }

        if (existingDefault == null) {
            try {
                FirebaseApp.initializeApp(appContext)
            } catch (e: Exception) {
                Log.w(BOOTSTRAP_TAG, "Default FirebaseApp auto-init unavailable: ${e.message}")
            }
        }
    }

    fun isFirebaseConfigured(context: Context): Boolean {
        ensureInitialized(context)
        val existingDefault = FirebaseApp.getApps(context.applicationContext)
            .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        return existingDefault != null && isValidFirebaseApp(existingDefault)
    }

    fun resolveWebClientId(context: Context): String? {
        val fromResources = try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            ""
        }
        if (fromResources.isNotBlank() && !isPlaceholderValue(fromResources)) {
            return fromResources
        }
        val fromRuntime = BuildConfig.RUNTIME_FIREBASE_WEB_CLIENT_ID.trim()
        if (fromRuntime.isNotBlank() && !isPlaceholderValue(fromRuntime)) {
            return fromRuntime
        }
        return null
    }

    private fun isValidFirebaseApp(app: FirebaseApp): Boolean {
        val opts = app.options
        val apiKey = opts.apiKey.trim()
        val appId = opts.applicationId.trim()
        val projectId = opts.projectId.orEmpty().trim()
        return apiKey.isNotBlank() &&
            appId.isNotBlank() &&
            projectId.isNotBlank() &&
            !isPlaceholderValue(apiKey) &&
            !isPlaceholderValue(projectId)
    }

    private fun isPlaceholderValue(value: String): Boolean {
        return value.contains(PLACEHOLDER_MARKER, ignoreCase = true) ||
            value.equals(PLACEHOLDER_PROJECT, ignoreCase = true)
    }

    private fun buildFallbackFirebaseOptions(context: Context): FirebaseOptions? {
        val apiKey = firstValid(
            BuildConfig.RUNTIME_FIREBASE_API_KEY,
            safeString(context, R.string.gsp_firebase_api_key)
        )
        val appId = firstValid(
            BuildConfig.RUNTIME_FIREBASE_APP_ID,
            safeString(context, R.string.gsp_firebase_app_id)
        )
        val projectId = firstValid(
            BuildConfig.RUNTIME_FIREBASE_PROJECT_ID,
            safeString(context, R.string.gsp_firebase_project_id)
        )
        if (apiKey == null || appId == null || projectId == null) {
            return null
        }

        val builder = FirebaseOptions.Builder()
            .setApiKey(apiKey)
            .setApplicationId(appId)
            .setProjectId(projectId)

        val storageBucket = firstValid(
            BuildConfig.RUNTIME_FIREBASE_STORAGE_BUCKET,
            safeString(context, R.string.gsp_firebase_storage_bucket)
        )
        if (storageBucket != null) {
            builder.setStorageBucket(storageBucket)
        }
        val senderId = firstValid(
            BuildConfig.RUNTIME_FIREBASE_SENDER_ID,
            safeString(context, R.string.gsp_firebase_sender_id)
        )
        if (senderId != null) {
            builder.setGcmSenderId(senderId)
        }
        return builder.build()
    }

    private fun firstValid(primary: String, secondary: String): String? {
        val p = primary.trim()
        if (p.isNotBlank() && !isPlaceholderValue(p)) return p
        val s = secondary.trim()
        if (s.isNotBlank() && !isPlaceholderValue(s)) return s
        return null
    }

    private fun safeString(context: Context, resId: Int): String {
        return try {
            context.getString(resId).trim()
        } catch (_: Exception) {
            ""
        }
    }
}
