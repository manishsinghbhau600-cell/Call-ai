package com.example.data.repository

import android.util.Log
import com.example.data.model.AiCallSummaryResult
import com.example.data.model.AiTurnReply
import com.example.data.model.SpeakerRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiRepo"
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

class GeminiAiRepository {

    private val turnSchema = Schema.obj(
        properties = mapOf(
            "assistantReply" to Schema.string(
                description = "Natural, concise spoken reply to the caller (1-2 sentences)."
            ),
            "detectedPurpose" to Schema.string(
                description = "Short category such as Delivery, Appointment, Work, Sales, Family, Finance, Urgent, or Unknown."
            ),
            "extractedDetails" to Schema.string(
                description = "Key facts mentioned so far (dates, times, names, callback numbers, order IDs)."
            ),
            "isUrgent" to Schema.boolean(description = "True if caller indicates urgency or emergency."),
            "shouldOfferTakeover" to Schema.boolean(
                description = "True if the user should consider taking over the call."
            ),
        )
    )

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "purposeTag" to Schema.string(
                description = "Concise 1-2 word caller purpose label."
            ),
            "shortSummary" to Schema.string(
                description = "One-sentence call summary under 160 characters."
            ),
            "detailedSummary" to Schema.string(
                description = "Structured 2-4 sentence summary covering who called, why, and outcome."
            ),
            "extractedInfo" to Schema.string(
                description = "Important extracted facts such as time, address, amount, reference code, or callback number."
            ),
            "importantFlag" to Schema.boolean(
                description = "True if the call requires prompt user attention."
            ),
            "suggestedFollowUp" to Schema.string(
                description = "Short actionable reminder title for the user, or empty string if none needed."
            ),
        )
    )

    private fun buildTurnConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = turnSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildSummaryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = summarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTurnModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTurnConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTurnModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTurnConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primarySummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildSummaryConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackSummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildSummaryConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
    ): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) buf.append(text)
                }
                buf.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) buf.append(text)
            }
            buf.toString()
        }
    }

    suspend fun generateAssistantTurn(
        callerName: String,
        callerNumber: String,
        languageName: String,
        customInstructions: String,
        greetingMessage: String,
        transcript: List<Pair<SpeakerRole, String>>,
    ): Result<AiTurnReply> = try {
        val historyText = transcript.joinToString("\n") { (role, text) ->
            "${role.label}: $text"
        }
        val prompt = """
            You are Call AI, a polite, natural personal phone call assistant answering on behalf of the user.
            Respond in: $languageName.
            Caller metadata: name="$callerName", number="$callerNumber".
            Opening greeting already configured: "$greetingMessage".
            User custom instructions: "$customInstructions".

            Ask who is calling and why they are calling if not yet clear. Keep assistantReply concise (1-2 spoken sentences) and natural for text-to-speech. Never reveal private user information.

            Conversation so far:
            $historyText
        """.trimIndent()

        val rawJson = streamJsonWithFallback(primaryTurnModel, fallbackTurnModel, prompt)
        if (rawJson.isBlank()) {
            return Result.failure(IllegalStateException("AI returned an empty response."))
        }
        val obj = JSONObject(rawJson)
        Result.success(
            AiTurnReply(
                assistantReply = obj.optString("assistantReply").ifBlank {
                    "Thank you for sharing that. Is there anything urgent I should pass along?"
                },
                detectedPurpose = obj.optString("detectedPurpose").ifBlank { "General" },
                extractedDetails = obj.optString("extractedDetails"),
                isUrgent = obj.optBoolean("isUrgent", false),
                shouldOfferTakeover = obj.optBoolean("shouldOfferTakeover", false),
            )
        )
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Assistant turn timed out", e)
        Result.failure(Exception("AI response timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Assistant turn failed", e)
        Result.failure(e)
    }

    suspend fun summarizeCall(
        callerName: String,
        callerNumber: String,
        transcript: List<Pair<SpeakerRole, String>>,
        languageName: String,
    ): Result<AiCallSummaryResult> = try {
        val historyText = transcript.joinToString("\n") { (role, text) ->
            "${role.label}: $text"
        }
        val prompt = """
            Analyze this phone call transcript screened by Call AI and produce an accurate summary in $languageName.
            Caller: $callerName ($callerNumber).

            Transcript:
            $historyText
        """.trimIndent()

        val rawJson = streamJsonWithFallback(primarySummaryModel, fallbackSummaryModel, prompt)
        if (rawJson.isBlank()) {
            return Result.failure(IllegalStateException("AI returned an empty summary."))
        }
        val obj = JSONObject(rawJson)
        Result.success(
            AiCallSummaryResult(
                purposeTag = obj.optString("purposeTag").ifBlank { "General" },
                shortSummary = obj.optString("shortSummary").ifBlank { "Screened call from $callerName." },
                detailedSummary = obj.optString("detailedSummary").ifBlank { "Call handled by Call AI." },
                extractedInfo = obj.optString("extractedInfo"),
                importantFlag = obj.optBoolean("importantFlag", false),
                suggestedFollowUp = obj.optString("suggestedFollowUp"),
            )
        )
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Call summary timed out", e)
        Result.failure(Exception("Summary generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Call summary failed", e)
        Result.failure(e)
    }
}
