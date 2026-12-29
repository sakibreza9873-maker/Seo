package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.example.core.isFirebaseInitialized
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

/**
 * SHA-1 / SHA-256 Play Release Checklist (must all be registered in Firebase Console
 * for package com.minesaf.in alongside google-services.json client_type: 3 Web Client ID):
 * 1. debug.keystore SHA-1/SHA-256 (local / AI Studio debug APK testing)
 * 2. Upload key keystore SHA-1/SHA-256 (my-upload-key.jks for signed uploads)
 * 3. Google Play App Signing key SHA-1/SHA-256 (Play Console -> App integrity)
 */
private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId).trim() }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
}

private fun is28404OrTokenError(t: Throwable): Boolean {
    val msg = (t.message.orEmpty() + " " + t.localizedMessage.orEmpty() + " " + (t.cause?.message.orEmpty()))
    return msg.contains("28404") ||
        msg.contains("Failed to retrieve an ID token", ignoreCase = true) ||
        msg.contains("no credentials", ignoreCase = true) ||
        t is NoCredentialException
}

private fun friendlyAuthErrorMessage(t: Throwable): String {
    val msg = (t.message.orEmpty() + " " + t.localizedMessage.orEmpty())
    return when {
        t is FirebaseAuthInvalidUserException && t.errorCode == "ERROR_USER_DISABLED" ->
            "This SKRIPZO account has been blocked by an administrator. Contact support@minesaf.in for help."
        is28404OrTokenError(t) ->
            "Unable to sign in with Google right now. Please check your Google account on this device and try again."
        msg.contains("network", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ->
            "Network issue while signing in. Please check your internet connection and tap Retry."
        msg.contains("10:", ignoreCase = false) || msg.contains("DEVELOPER_ERROR", ignoreCase = true) ->
            "Google Sign-In is temporarily unavailable for this build. Please update SKRIPZO or try again later."
        else -> "Google Sign-In could not be completed. Please try again."
    }
}

private suspend fun signInWithCredentialOption(
    activityContext: Context,
    credentialManager: CredentialManager,
    request: GetCredentialRequest
): FirebaseUser? {
    val cred = credentialManager.getCredential(activityContext, request).credential
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val res = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        return res.user ?: Firebase.auth.currentUser
    }
    throw IllegalStateException("Unexpected credential type returned.")
}

/**
 * Silent auto sign-in using a single GetGoogleIdOption per request.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser?) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (!isFirebaseInitialized(context)) {
        onUnauthenticated()
        return
    }
    val existing = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existing != null) {
        onAuthSuccess(existing)
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context as? Activity ?: context
            val user = signInWithCredentialOption(activityContext, credentialManager, request)
            if (user != null) onAuthSuccess(user) else onUnauthenticated()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In with resilient dual-path Credential Manager fallback:
 * 1. Try GetGoogleIdOption(filterByAuthorizedAccounts = false, autoSelectEnabled = false)
 * 2. Fall back to GetSignInWithGoogleOption on NoCredentialException or [28404]
 * 3. If [28404] still occurs, clear stale Credential Manager state once and retry cleanly.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser?) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isFirebaseInitialized(context)) {
        onAuthError("Unable to connect right now. Please install the official SKRIPZO app and try again.")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        Log.e(AUTH_TAG, "Google Sign-In config missing: default_web_client_id not found (check google-services.json client_type: 3).")
        onAuthError("Google Sign-In configuration is missing in this build. Please update the app.")
        return
    }
    val googleIdRequest = GetCredentialRequest.Builder()
        .addCredentialOption(
            GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
        )
        .build()
    val signInButtonRequest = GetCredentialRequest.Builder()
        .addCredentialOption(
            GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        )
        .build()

    scope.launch {
        val activityContext = context as? Activity ?: context
        try {
            val user = try {
                signInWithCredentialOption(activityContext, credentialManager, googleIdRequest)
            } catch (e: GetCredentialCancellationException) {
                throw e
            } catch (firstErr: Exception) {
                if (firstErr is CancellationException) throw firstErr
                if (!is28404OrTokenError(firstErr) && firstErr !is GetCredentialException) {
                    throw firstErr
                }
                Log.w(AUTH_TAG, "Primary Google ID flow failed (${firstErr.javaClass.simpleName}); falling back to SignInWithGoogleOption.", firstErr)
                try {
                    signInWithCredentialOption(activityContext, credentialManager, signInButtonRequest)
                } catch (e: GetCredentialCancellationException) {
                    throw e
                } catch (secondErr: Exception) {
                    if (secondErr is CancellationException) throw secondErr
                    if (!is28404OrTokenError(secondErr)) throw secondErr
                    Log.w(AUTH_TAG, "Fallback flow returned token/credential error; clearing stale credential state and retrying once.", secondErr)
                    runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                    signInWithCredentialOption(activityContext, credentialManager, signInButtonRequest)
                }
            }
            if (user != null) {
                onAuthSuccess(user)
            } else {
                onAuthError("Google Sign-In could not be completed. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}")
            onAuthCancelled()
        } catch (e: FirebaseAuthInvalidUserException) {
            Log.w(AUTH_TAG, "Firebase user disabled or invalid: ${e.errorCode}", e)
            onAuthError(friendlyAuthErrorMessage(e))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(
                AUTH_TAG,
                "Google Sign-In failed. Checklist: verify SHA-1/SHA-256 (debug, upload, Play App Signing) in Firebase Console and client_type=3 Web Client ID.",
                e
            )
            onAuthError(friendlyAuthErrorMessage(e))
        }
    }
}

/**
 * Clears Credential Manager state and signs out of FirebaseAuth inside NonCancellable.
 */
fun performGoogleSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
