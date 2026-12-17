package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiTurn(
    val isUserPrompt: Boolean,
    val text: String
)

class AiRepository {

    private fun createModel(modelName: String, level: ThinkingLevel, sysPrompt: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(sysPrompt) }
        )

    private val chatSystemPrompt =
        "You are TOGETHER AI, a helpful, concise, and intelligent collaborator embedded inside a private conversation on the TOGETHER Global Presence Platform. " +
            "Only use the messages explicitly provided to you. Respect user privacy and answer clearly."

    private val supportSystemPrompt =
        "You are TOGETHER Customer Support AI. Help users troubleshoot Google Sign-In, 2FA, end-to-end encryption safety numbers, " +
            "calls, Together Watch, Dual Screen Mode, and privacy settings clearly and accurately."

    private val primaryChatModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, chatSystemPrompt)
    }

    private val fallbackChatModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, chatSystemPrompt)
    }

    private val primarySupportModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, supportSystemPrompt)
    }

    private val fallbackSupportModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, supportSystemPrompt)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamConversationAiReply(
        historyTurns: List<AiTurn>,
        promptText: String,
        explicitContextSnippet: String? = null
    ): Flow<Result<String>> = flow {
        val historyContent: List<Content> = historyTurns.takeLast(16).map { turn ->
            content(role = if (turn.isUserPrompt) "user" else "model") {
                text(turn.text)
            }
        }
        val finalPrompt = buildString {
            if (!explicitContextSnippet.isNullOrBlank()) {
                append("Explicitly shared message context:\n")
                append(explicitContextSnippet)
                append("\n\nUser request:\n")
            }
            append(promptText)
        }
        try {
            val full = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = historyContent)
                val buffer = StringBuilder()
                chat.sendMessageStream(finalPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(Result.success(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (full.isBlank()) {
                emit(Result.failure(IllegalStateException("Gemini returned an empty response.")))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI streaming timed out", e)
            emit(Result.failure(IllegalStateException("AI request timed out. Please try again.")))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI streaming failed", e)
            emit(Result.failure(e))
        }
    }

    suspend fun generateQuickAssistantText(prompt: String, isSupport: Boolean = false): Result<String> {
        val primary = if (isSupport) primarySupportModel else primaryChatModel
        val fallback = if (isSupport) fallbackSupportModel else fallbackChatModel
        return try {
            val text = runWithFallback(primary, fallback) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty response."))
            } else {
                Result.success(text.trim())
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quick AI call timed out", e)
            Result.failure(IllegalStateException("AI request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick AI call failed", e)
            Result.failure(e)
        }
    }
}
