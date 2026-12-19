package com.gaikwad.expensetracker.data.sync

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.gaikwad.expensetracker.BuildConfig
import com.gaikwad.expensetracker.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AuthUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null
)

sealed interface AuthActionResult {
    data class Success(val user: AuthUser) : AuthActionResult
    data object Cancelled : AuthActionResult
    data class Error(val message: String) : AuthActionResult
}

interface AuthProvider {
    fun currentUser(): AuthUser?
    fun authStateFlow(): Flow<AuthUser?>
    suspend fun attemptAutoSignIn(context: Context): AuthActionResult
    suspend fun signInWithGoogle(context: Context): AuthActionResult
    suspend fun signOut(context: Context)
}

internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isCanceled) {
            continuation.cancel()
        } else {
            val ex = task.exception
            if (ex != null) {
                continuation.resumeWithException(ex)
            } else {
                @Suppress("UNCHECKED_CAST")
                continuation.resume(task.result as T)
            }
        }
    }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class FirebaseAuthProvider : AuthProvider {

    private fun getAuthOrNull(): FirebaseAuth? = try {
        Firebase.auth
    } catch (_: Exception) {
        null
    }

    override fun currentUser(): AuthUser? {
        val user = getAuthOrNull()?.currentUser ?: return null
        if (user.uid.isBlank()) return null
        return AuthUser(
            uid = user.uid,
            email = user.email,
            displayName = user.displayName
        )
    }

    override fun authStateFlow(): Flow<AuthUser?> = callbackFlow {
        val auth = getAuthOrNull()
        if (auth == null) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val u = firebaseAuth.currentUser
            trySend(
                if (u != null && u.uid.isNotBlank()) {
                    AuthUser(uid = u.uid, email = u.email, displayName = u.displayName)
                } else {
                    null
                }
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun attemptAutoSignIn(context: Context): AuthActionResult {
        currentUser()?.let { return AuthActionResult.Success(it) }
        val activity = context.findActivity()
            ?: return AuthActionResult.Error("No Activity context available for silent sign-in")
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return AuthActionResult.Error("Missing default_web_client_id configuration")
        }
        val auth = getAuthOrNull()
            ?: return AuthActionResult.Error("Firebase Auth not initialized")

        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).awaitResult()
                currentUser()?.let { AuthActionResult.Success(it) }
                    ?: AuthActionResult.Error("Sign-in succeeded but user profile unavailable")
            } else {
                AuthActionResult.Error("Unexpected credential type")
            }
        } catch (e: NoCredentialException) {
            if (BuildConfig.DEBUG) Log.d("Auth", "No authorized Google credentials found for silent sign-in", e)
            AuthActionResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AuthActionResult.Cancelled
        }
    }

    override suspend fun signInWithGoogle(context: Context): AuthActionResult {
        val activity = context.findActivity()
            ?: return AuthActionResult.Error("Unable to launch Google Sign-In without an Activity context")
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return AuthActionResult.Error("Google Sign-In configuration missing: default_web_client_id not found")
        }
        val auth = getAuthOrNull()
            ?: return AuthActionResult.Error("Firebase Auth is not initialized")

        return try {
            val credentialManager = CredentialManager.create(context)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).awaitResult()
                currentUser()?.let { AuthActionResult.Success(it) }
                    ?: AuthActionResult.Error("Google authentication failed to return user session")
            } else {
                AuthActionResult.Error("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            AuthActionResult.Cancelled
        } catch (e: NoCredentialException) {
            if (BuildConfig.DEBUG) Log.w("Auth", "No Google credentials available on device", e)
            AuthActionResult.Error("No Google account found on this device. Please sign in to Google in Android Settings first.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e("Auth", "Google Sign-In failed", e)
            AuthActionResult.Error(e.localizedMessage ?: "Google Sign-In failed")
        }
    }

    override suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    getAuthOrNull()?.signOut()
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w("Auth", "Failed to sign out FirebaseAuth: ${e.message}")
                }
            }
        }
    }
}
