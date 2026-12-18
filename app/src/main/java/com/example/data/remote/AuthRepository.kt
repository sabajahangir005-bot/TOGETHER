package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.example.crypto.CryptoEngine
import com.example.data.local.LocalVaultStore
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Active authenticated mobile session.
 */
data class AuthenticatedSession(
    val userId: String,
    val phoneE164: String,
    val countryName: String,
    val countryIso: String,
    val dialCode: String,
    val displayName: String,
    val isDevMode: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Clean authentication contract so production SMS/OTP verification can be plugged in later
 * without changing the UI or session state management.
 */
interface PhoneAuthProviderStrategy {
    val isOtpVerificationRequired: Boolean
    fun authenticate(
        context: Context,
        dialCode: String,
        countryName: String,
        countryIso: String,
        rawPhoneNumber: String
    ): Result<AuthenticatedSession>
}

/**
 * Development-mode mobile number authentication provider.
 * Bypasses SMS / OTP / Firebase Phone Auth during testing, immediately creates or
 * retrieves the user's account from the entered mobile number, and grants direct access.
 */
class DevModePhoneAuthProvider : PhoneAuthProviderStrategy {
    override val isOtpVerificationRequired: Boolean = false

    override fun authenticate(
        context: Context,
        dialCode: String,
        countryName: String,
        countryIso: String,
        rawPhoneNumber: String
    ): Result<AuthenticatedSession> {
        val digitsOnly = rawPhoneNumber.filter(Char::isDigit)
        if (digitsOnly.length < 6) {
            return Result.failure(IllegalArgumentException("Please enter a valid mobile number (at least 6 digits)."))
        }
        val normalizedLocal = if (digitsOnly.startsWith("0") && digitsOnly.length >= 8) {
            digitsOnly.drop(1)
        } else {
            digitsOnly
        }
        val cleanDial = if (dialCode.startsWith("+")) dialCode else "+$dialCode"
        val phoneE164 = "$cleanDial$normalizedLocal"
        val userId = "usr_" + CryptoEngine.sha256Hex("TOGETHER_MOBILE_AUTH:$phoneE164").take(24)

        val profile = LocalVaultStore.ensureMobileAccount(
            context = context,
            userId = userId,
            phoneE164 = phoneE164,
            countryName = countryName
        )

        return Result.success(
            AuthenticatedSession(
                userId = userId,
                phoneE164 = phoneE164,
                countryName = countryName,
                countryIso = countryIso,
                dialCode = cleanDial,
                displayName = profile.displayName,
                isDevMode = true,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }
}

object AuthRepository {
    private const val PREFS_NAME = "together_auth_session_prefs"
    private const val KEY_SESSION_JSON = "active_mobile_session"

    private var activeStrategy: PhoneAuthProviderStrategy = DevModePhoneAuthProvider()

    private val _sessionFlow = MutableStateFlow<AuthenticatedSession?>(null)
    private var initialized = false

    fun isOtpRequired(): Boolean = activeStrategy.isOtpVerificationRequired

    fun setAuthStrategyForTesting(strategy: PhoneAuthProviderStrategy) {
        activeStrategy = strategy
    }

    fun observeSession(context: Context): StateFlow<AuthenticatedSession?> {
        ensureLoaded(context)
        return _sessionFlow.asStateFlow()
    }

    fun currentSession(context: Context? = null): AuthenticatedSession? {
        if (context != null) ensureLoaded(context)
        return _sessionFlow.value
    }

    fun currentUserId(context: Context? = null): String? {
        if (context != null) ensureLoaded(context)
        return _sessionFlow.value?.userId
            ?: runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    }

    fun isUsingFirebaseAuth(context: Context): Boolean {
        return runCatching {
            FirebaseApp.getApps(context).isNotEmpty() && Firebase.auth.currentUser != null
        }.getOrDefault(false)
    }

    fun signInWithMobileNumber(
        context: Context,
        dialCode: String,
        countryName: String,
        countryIso: String,
        rawPhoneNumber: String
    ): Result<AuthenticatedSession> {
        ensureLoaded(context)
        val result = activeStrategy.authenticate(
            context = context.applicationContext,
            dialCode = dialCode,
            countryName = countryName,
            countryIso = countryIso,
            rawPhoneNumber = rawPhoneNumber
        )
        result.onSuccess { session ->
            persistSession(context, session)
            _sessionFlow.value = session
        }
        return result
    }

    fun signOut(context: Context, onSignOutComplete: () -> Unit = {}) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_JSON)
            .apply()
        _sessionFlow.value = null
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.auth.signOut()
            }
        }
        onSignOutComplete()
    }

    private fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SESSION_JSON, null)
            if (!raw.isNullOrBlank()) {
                val restored = runCatching {
                    val obj = JSONObject(raw)
                    AuthenticatedSession(
                        userId = obj.getString("userId"),
                        phoneE164 = obj.getString("phoneE164"),
                        countryName = obj.optString("countryName", "Pakistan"),
                        countryIso = obj.optString("countryIso", "PK"),
                        dialCode = obj.optString("dialCode", "+92"),
                        displayName = obj.optString("displayName", "TOGETHER User"),
                        isDevMode = obj.optBoolean("isDevMode", true),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                }.getOrNull()
                if (restored != null) {
                    LocalVaultStore.ensureMobileAccount(
                        context = context.applicationContext,
                        userId = restored.userId,
                        phoneE164 = restored.phoneE164,
                        countryName = restored.countryName
                    )
                    _sessionFlow.value = restored
                }
            }
            initialized = true
        }
    }

    private fun persistSession(context: Context, session: AuthenticatedSession) {
        val obj = JSONObject().apply {
            put("userId", session.userId)
            put("phoneE164", session.phoneE164)
            put("countryName", session.countryName)
            put("countryIso", session.countryIso)
            put("dialCode", session.dialCode)
            put("displayName", session.displayName)
            put("isDevMode", session.isDevMode)
            put("createdAtMillis", session.createdAtMillis)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_JSON, obj.toString())
            .commit()
    }
}
