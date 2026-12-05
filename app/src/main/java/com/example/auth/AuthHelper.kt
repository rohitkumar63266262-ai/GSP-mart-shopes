package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWebException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val AUTH_TAG = "Auth"
private const val AUTO_SIGN_IN_TIMEOUT_MS = 4500L
private const val CLEAR_CREDENTIAL_TIMEOUT_MS = 2500L

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private fun isConfigOrSignatureMismatchCancellation(e: GetCredentialCancellationException): Boolean {
    val msg = e.message.orEmpty().lowercase()
    return msg.contains("28444") ||
        msg.contains("16:") ||
        msg.contains("10:") ||
        msg.contains("developer") ||
        msg.contains("signature") ||
        msg.contains("whitelisted") ||
        msg.contains("reauth") ||
        msg.contains("matching credential") ||
        msg.contains("caller not")
}

private fun buildGoogleOAuthProvider(): OAuthProvider {
    return OAuthProvider.newBuilder("google.com")
        .addCustomParameter("prompt", "select_account")
        .setScopes(listOf("email", "profile"))
        .build()
}

// --- 1. GOOGLE SIGN-IN (CREDENTIAL MANAGER PRIMARY + STANDARD FIREBASE WEB OAUTH FALLBACK) ---

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    FirebaseBootstrap.ensureInitialized(context)

    val existingUser = Firebase.auth.currentUser
    if (existingUser != null) {
        onAuthSuccess(existingUser)
        return
    }

    scope.launch {
        // Recover any pending browser OAuth sign-in result if Android recreated the Activity
        try {
            val pendingTask = Firebase.auth.pendingAuthResult
            if (pendingTask != null) {
                val pendingResult = pendingTask.await()
                val pendingUser = pendingResult.user ?: Firebase.auth.currentUser
                if (pendingUser != null) {
                    onAuthSuccess(pendingUser)
                    return@launch
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "No pending browser OAuth session: ${e.message}")
        }

        val clientId = FirebaseBootstrap.resolveWebClientId(context)
        if (clientId == null) {
            onUnauthenticated()
            return@launch
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        try {
            val activityContext = context.findActivity() ?: context
            val response = withTimeoutOrNull(AUTO_SIGN_IN_TIMEOUT_MS) {
                credentialManager.getCredential(activityContext, request)
            }
            val cred = response?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = authResult.user ?: Firebase.auth.currentUser
                if (user != null) {
                    onAuthSuccess(user)
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    forceAccountPicker: Boolean = false
) {
    FirebaseBootstrap.ensureInitialized(context)

    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to find active screen for Google Sign-In.")
        return
    }

    val clientId = FirebaseBootstrap.resolveWebClientId(context)
    if (clientId == null) {
        // No local google-services.json Web Client ID available — seamlessly use standard Firebase Web OAuth
        Log.i(AUTH_TAG, "Web Client ID unavailable locally; using Firebase Web OAuth Google Sign-In.")
        signInWithGoogleWebOAuth(
            activity = activity,
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            onAuthCancelled = onAuthCancelled,
            scope = scope
        )
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            if (forceAccountPicker) {
                withTimeoutOrNull(CLEAR_CREDENTIAL_TIMEOUT_MS) {
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w(AUTH_TAG, "Could not clear previous credential state: ${e.message}")
                    }
                }
            }

            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                    .await()
                val signedInUser = authResult.user ?: Firebase.auth.currentUser
                if (signedInUser != null) {
                    onAuthSuccess(signedInUser)
                } else {
                    onAuthError("Google authentication succeeded, but Firebase session was not created.")
                }
            } else {
                Log.w(AUTH_TAG, "Unexpected credential type; falling back to Firebase Web OAuth.")
                launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            if (isConfigOrSignatureMismatchCancellation(e)) {
                Log.i(AUTH_TAG, "Detected APK signature/config mismatch; falling back to Firebase Web OAuth.")
                launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
            } else {
                onAuthCancelled()
            }
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "Credential Manager unavailable (${e.message}); falling back to Firebase Web OAuth.", e)
            launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(AUTH_TAG, "Credential Manager unsupported; falling back to Firebase Web OAuth.", e)
            launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w(AUTH_TAG, "Credential provider unconfigured; falling back to Firebase Web OAuth.", e)
            launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: GetCredentialException) {
            Log.w(AUTH_TAG, "Credential Manager error (${e.type}): ${e.message}; falling back to Firebase Web OAuth.", e)
            launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "Firebase Auth error (${e.errorCode}): ${e.message}", e)
            onAuthError("Firebase Auth Error (${e.errorCode}): ${e.localizedMessage ?: "Sign-in failed."}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed; trying Firebase Web OAuth fallback", e)
            launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
        }
    }
}

/**
 * Standard Firebase Web/Mobile OAuth Google Sign-In via Chrome Custom Tabs.
 * Works across all installed debug/release APKs regardless of local signing keystore SHA-1.
 */
fun signInWithGoogleWebOAuth(
    context: Context,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
    scope: CoroutineScope
) {
    FirebaseBootstrap.ensureInitialized(context)
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to find active screen for Google Sign-In.")
        return
    }
    signInWithGoogleWebOAuth(activity, onAuthSuccess, onAuthError, onAuthCancelled, scope)
}

private fun signInWithGoogleWebOAuth(
    activity: Activity,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        launchGoogleWebOAuthInternal(activity, onAuthSuccess, onAuthError, onAuthCancelled)
    }
}

private suspend fun launchGoogleWebOAuthInternal(
    activity: Activity,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    if (!FirebaseBootstrap.isFirebaseConfigured(activity)) {
        onAuthError(
            "Firebase project configuration is missing in this build. " +
                "Ensure app/google-services.json or FIREBASE_* build environment variables are set."
        )
        return
    }

    try {
        val pendingTask = Firebase.auth.pendingAuthResult
        val authResult = if (pendingTask != null) {
            pendingTask.await()
        } else {
            Firebase.auth
                .startActivityForSignInWithProvider(activity, buildGoogleOAuthProvider())
                .await()
        }
        val signedInUser = authResult.user ?: Firebase.auth.currentUser
        if (signedInUser != null) {
            onAuthSuccess(signedInUser)
        } else {
            onAuthError("Google authentication succeeded, but Firebase session was not created.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthWebException) {
        Log.w(AUTH_TAG, "Web OAuth sign-in interrupted (${e.errorCode}): ${e.message}", e)
        if (e.errorCode.equals("ERROR_WEB_CONTEXT_CANCELED", ignoreCase = true)) {
            onAuthCancelled()
        } else {
            onAuthError("Google Sign-In Error (${e.errorCode}): ${e.localizedMessage ?: "Please try again."}")
        }
    } catch (e: FirebaseAuthUserCollisionException) {
        Log.e(AUTH_TAG, "Account collision during Google Sign-In", e)
        onAuthError(e.localizedMessage ?: "This Google account is linked to another sign-in method.")
    } catch (e: FirebaseAuthException) {
        Log.e(AUTH_TAG, "Firebase Web OAuth error (${e.errorCode}): ${e.message}", e)
        onAuthError("Firebase Auth Error (${e.errorCode}): ${e.localizedMessage ?: "Sign-in failed."}")
    } catch (e: Exception) {
        val msg = e.localizedMessage.orEmpty()
        if (msg.contains("canceled", ignoreCase = true) || msg.contains("cancelled", ignoreCase = true)) {
            onAuthCancelled()
        } else {
            Log.e(AUTH_TAG, "Firebase Web OAuth Google Sign-In failed", e)
            onAuthError(msg.ifBlank { "Google Sign-In failed. Please check your internet connection and retry." })
        }
    }
}

// --- 2. SIGN-OUT ---

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(CLEAR_CREDENTIAL_TIMEOUT_MS) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
