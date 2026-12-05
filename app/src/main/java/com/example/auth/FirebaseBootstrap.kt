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
 * Ensures FirebaseApp is initialized cleanly at runtime even if the APK was built
 * without a physical local google-services.json (or with a CI placeholder file) by
 * falling back to standard Firebase Web/Mobile options supplied via BuildConfig.
 */
object FirebaseBootstrap {

    fun ensureInitialized(context: Context) {
        val appContext = context.applicationContext
        val existingApps = FirebaseApp.getApps(appContext)
        val existingDefault = existingApps.firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

        val existingIsValid = existingDefault != null && isValidFirebaseApp(existingDefault)
        if (existingIsValid) return

        val runtimeOptions = buildRuntimeFirebaseOptions()
        if (runtimeOptions != null) {
            try {
                existingDefault?.delete()
                FirebaseApp.initializeApp(appContext, runtimeOptions)
                Log.i(BOOTSTRAP_TAG, "Initialized FirebaseApp from runtime BuildConfig options.")
            } catch (e: Exception) {
                Log.e(BOOTSTRAP_TAG, "Failed to initialize FirebaseApp from runtime options", e)
            }
            return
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

    private fun buildRuntimeFirebaseOptions(): FirebaseOptions? {
        val apiKey = BuildConfig.RUNTIME_FIREBASE_API_KEY.trim()
        val appId = BuildConfig.RUNTIME_FIREBASE_APP_ID.trim()
        val projectId = BuildConfig.RUNTIME_FIREBASE_PROJECT_ID.trim()
        if (apiKey.isBlank() || appId.isBlank() || projectId.isBlank()) {
            return null
        }
        if (isPlaceholderValue(apiKey) || isPlaceholderValue(projectId)) {
            return null
        }
        val builder = FirebaseOptions.Builder()
            .setApiKey(apiKey)
            .setApplicationId(appId)
            .setProjectId(projectId)

        val storageBucket = BuildConfig.RUNTIME_FIREBASE_STORAGE_BUCKET.trim()
        if (storageBucket.isNotBlank()) {
            builder.setStorageBucket(storageBucket)
        }
        val senderId = BuildConfig.RUNTIME_FIREBASE_SENDER_ID.trim()
        if (senderId.isNotBlank()) {
            builder.setGcmSenderId(senderId)
        }
        return builder.build()
    }
}
