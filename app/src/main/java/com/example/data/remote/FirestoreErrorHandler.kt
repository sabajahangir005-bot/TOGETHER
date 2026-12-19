package com.example.data.remote

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

data class DiagnosticEvent(
    val timestampMs: Long = System.currentTimeMillis(),
    val tag: String,
    val level: String,
    val detail: String
)

object ConnectionDiagnostics {
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val eventsFlow: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    private val _cloudStatus = MutableStateFlow("Initializing Firebase...")
    val cloudStatusFlow: StateFlow<String> = _cloudStatus.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastErrorFlow: StateFlow<String?> = _lastError.asStateFlow()

    fun setCloudStatus(status: String) {
        _cloudStatus.value = status
    }

    fun clearLastError() {
        _lastError.value = null
    }

    fun record(tag: String, level: String, detail: String, isError: Boolean = false) {
        if (isError) {
            _lastError.value = "$tag: $detail"
            Log.e(tag, detail)
        } else {
            Log.i(tag, detail)
        }
        val next = (listOf(DiagnosticEvent(System.currentTimeMillis(), tag, level, detail)) + _events.value).take(40)
        _events.value = next
    }
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val fsEx = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rootError = fsEx
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val activeMobileUid = AuthRepository.currentUserId()
    val hasFirebaseApp = runCatching { FirebaseApp.getApps().isNotEmpty() }.getOrDefault(false)
    val currentUser = if (hasFirebaseApp) {
        runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    } else null

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("firebaseUid", currentUser?.uid)
        put("mobileSessionUid", activeMobileUid)
        put("email", currentUser?.email)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorCode = fsEx?.code?.name ?: "EXCEPTION"
    val errorInfoJson = JSONObject().apply {
        put("code", errorCode)
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    ConnectionDiagnostics.setCloudStatus("Cloud Error ($errorCode)")
    ConnectionDiagnostics.record(
        tag = "FirestoreError",
        level = "ERROR",
        detail = "$errorCode on ${operationType.value} $path: ${rootError.message ?: rootError.javaClass.simpleName}",
        isError = true
    )
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
