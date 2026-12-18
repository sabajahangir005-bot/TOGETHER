package com.example.data.remote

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
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object AuthRepository {

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = resolveDefaultWebClientId(context) ?: run {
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
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = signInWithGoogleIdToken(token)
                    withContext(Dispatchers.Main) {
                        if (result.isSuccess) onAuthSuccess() else onUnauthenticated()
                    }
                } else {
                    withContext(Dispatchers.Main) { onUnauthenticated() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { onUnauthenticated() }
            }
        }
    }

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        firebaseAuthProvider: () -> FirebaseAuth = { Firebase.auth }
    ): Result<FirebaseUser> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google Sign-In returned an empty ID token."))
        }
        return try {
            val firebaseAuth = firebaseAuthProvider()
            val authResult = firebaseAuth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).await()
            val user = authResult.user ?: firebaseAuth.currentUser
            if (user != null) {
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Firebase sign-in completed without an active user session."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase signInWithCredential failed", e)
            Result.failure(e)
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context")
            return
        }
        val clientId = resolveDefaultWebClientId(context) ?: run {
            onAuthError("Google Sign-In configuration missing: add GOOGLE_SERVICES_JSON secret and rebuild APK.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val signInResult = signInWithGoogleIdToken(token)
                    withContext(Dispatchers.Main) {
                        signInResult.onSuccess {
                            onAuthSuccess()
                        }.onFailure { err ->
                            val msg = when (err) {
                                is FirebaseAuthException ->
                                    "Firebase Auth [${err.errorCode}]: ${err.localizedMessage ?: "Sign-in rejected"}"
                                else ->
                                    err.localizedMessage ?: "Firebase authentication failed"
                            }
                            onAuthError(msg)
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onAuthError("Unexpected credential type (${cred.type}) returned by Google Sign-In.")
                    }
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: e.message?.takeIf { it.isNotBlank() }
                withContext(Dispatchers.Main) {
                    if (detail != null &&
                        !detail.contains("activity is cancelled by the user", ignoreCase = true) &&
                        !detail.contains("user canceled", ignoreCase = true) &&
                        !detail.contains("user cancelled", ignoreCase = true)
                    ) {
                        onAuthError("Google Sign-In did not complete: $detail")
                    } else {
                        onAuthCancelled()
                    }
                }
            } catch (e: GetCredentialException) {
                Log.e(TAG, "CredentialManager error [${e.type}]: ${e.errorMessage}", e)
                val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: e.localizedMessage
                    ?: e.type
                withContext(Dispatchers.Main) {
                    onAuthError("Google Sign-In error (${e.javaClass.simpleName}): $detail")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                withContext(Dispatchers.Main) {
                    onAuthError(e.localizedMessage ?: "Google Sign-In failed")
                }
            }
        }
    }

    /**
     * Real Firebase Phone Auth OTP verification (can sign in or link to current Google user).
     */
    fun startPhoneVerification(
        context: Context,
        phoneE164: String,
        onCodeSent: (String) -> Unit,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onError("Phone verification requires an active Activity.")
            return
        }
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onAutoVerified(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.e(TAG, "Phone verification failed", e)
                onError(e.localizedMessage ?: "Phone verification failed. Ensure Phone Auth is enabled in Firebase Console.")
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId)
            }
        }
        val options = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(phoneE164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun completePhoneVerification(
        credential: PhoneAuthCredential,
        linkToExistingUser: Boolean
    ): Result<Unit> {
        return try {
            val currentUser = Firebase.auth.currentUser
            if (linkToExistingUser && currentUser != null) {
                currentUser.linkWithCredential(credential).await()
            } else {
                Firebase.auth.signInWithCredential(credential).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Phone credential sign-in/link failed", e)
            Result.failure(e)
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    private fun resolveDefaultWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
