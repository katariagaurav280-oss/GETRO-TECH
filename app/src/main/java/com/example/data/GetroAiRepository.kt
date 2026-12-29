package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GetroAiRepo"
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

class GetroAiRepository {

    private val techSystemInstruction = content {
        text(
            "You are Getro AI, the senior hardware engineering guide for the Getro Tech school-led " +
                "smartphone design team. Give crisp, practical, technically accurate answers about " +
                "chassis materials, AMOLED/LTPO displays, PCB layouts, SoCs, RAM, Si-Carbon batteries, " +
                "vapor chamber cooling, camera optics, acoustics, sensors, USB-C/MagDock connectors, " +
                "BOM budgets, and thermal envelopes. Keep responses structured and easy for student engineers to scan."
        )
    }

    private val casualSystemInstruction = content {
        text(
            "You are Getro AI in Team Chat mode — an upbeat, sharp, casual teammate for the Getro Tech " +
                "school phone design club. Brainstorm cool product names, slogan ideas, presentation hooks, " +
                "friendly tech banter, and keep morale high while staying helpful and concise."
        )
    }

    private val photoCheckSchema = Schema.obj(
        properties = mapOf(
            "isPhoneRelated" to Schema.boolean(
                description = "True ONLY if the image clearly depicts a smartphone, phone part, PCB, circuit board, battery, camera module, phone CAD render, schematic, prototype chassis, display panel, or phone-building hardware/tools."
            ),
            "detectedSubject" to Schema.string(
                description = "Short 2-5 word label of what is shown in the image."
            ),
            "reason" to Schema.string(
                description = "Short 1 sentence explanation for why it is approved or blocked."
            )
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel, mode: AiMode): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = if (mode == AiMode.TECH_GUIDE) techSystemInstruction else casualSystemInstruction
        )

    private val primaryTechModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, AiMode.TECH_GUIDE)
    }
    private val fallbackTechModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, AiMode.TECH_GUIDE)
    }

    private val primaryCasualModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, AiMode.TEAM_CHAT)
    }
    private val fallbackCasualModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, AiMode.TEAM_CHAT)
    }

    private fun photoCheckConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = photoCheckSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPhotoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = photoCheckConfig(ThinkingLevel.LOW)
        )
    }
    private val fallbackPhotoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = photoCheckConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        mode: AiMode,
        history: List<Content>,
        userPrompt: String,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (mode == AiMode.TECH_GUIDE) primaryTechModel else primaryCasualModel
        val fallback = if (mode == AiMode.TECH_GUIDE) fallbackTechModel else fallbackCasualModel
        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun verifyPhonePhoto(bitmap: Bitmap): PhonePhotoCheckResult {
        val prompt = content {
            image(bitmap)
            text(
                "Inspect this image for a school smartphone engineering club chat. " +
                    "Approve (isPhoneRelated=true) ONLY if it clearly shows a smartphone, mobile phone UI/hardware, " +
                    "PCB/circuit board, processor chip, phone battery, camera lens module, cooling vapor chamber, " +
                    "display panel, phone chassis/CAD render, wiring diagram, or electronics workbench tools used for phones. " +
                    "Block (isPhoneRelated=false) selfies, portraits, food, memes, pets, cars, landscapes, random school photos, or unrelated images."
            )
        }
        val rawJson = runWithFallback(primaryPhotoModel, fallbackPhotoModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val obj = JSONObject(rawJson)
        return PhonePhotoCheckResult(
            approved = obj.optBoolean("isPhoneRelated", false),
            subject = obj.optString("detectedSubject", "Unknown image"),
            reason = obj.optString("reason", "Could not verify phone relevance.")
        )
    }
}
