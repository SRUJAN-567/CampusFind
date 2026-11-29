package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class MilestoneVerificationResult(
    val verified: Boolean,
    val confidence: Int,
    val detectedObject: String,
    val reason: String
)

class MilestoneVisionAgent {
    private companion object {
        const val TAG = "MilestoneVisionAgent"
        const val TIMEOUT_MS = 60_000L
    }

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "verified" to Schema.boolean(description = "True only if the photo clearly matches the campus lost-and-found milestone requirement"),
            "confidence" to Schema.integer(description = "Confidence score from 0 to 100"),
            "detectedObject" to Schema.string(description = "Short label of the primary item or campus scene detected in the photo"),
            "reason" to Schema.string(description = "One friendly Gen-Z style sentence explaining why the photo passed or what needs to be shown clearly")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = verificationSchema
            }
        )
    }

    suspend fun verifyMilestonePhoto(
        taskTitle: String,
        verificationCriteria: String,
        bitmap: Bitmap
    ): MilestoneVerificationResult {
        return try {
            val prompt = buildString {
                appendLine("You are the CampusFind AI Vision Verifier.")
                appendLine("A student submitted a photo to prove completion of a daily campus lost-and-found milestone.")
                appendLine("Milestone task: $taskTitle")
                appendLine("Verification criteria: $verificationCriteria")
                appendLine("Inspect the attached photo carefully:")
                appendLine("- Set verified=true ONLY if the photo plausibly shows real-world evidence satisfying the criteria (e.g. an item/desk/backpack/student space/notebook/keys/water bottle/electronics/campus spot, not a blank/black/blurry accidental frame or completely unrelated meme).")
                appendLine("- Provide confidence (0-100), detectedObject (2-5 words), and reason (1 concise helpful sentence under 180 chars).")
            }

            val response = withTimeout(TIMEOUT_MS) {
                model.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            }

            val rawJson = response.text
                ?: throw IllegalStateException("AI Vision agent returned an empty response.")

            val json = JSONObject(rawJson)
            MilestoneVerificationResult(
                verified = json.optBoolean("verified", false),
                confidence = json.optInt("confidence", 0).coerceIn(0, 100),
                detectedObject = json.optString("detectedObject", "Scene analyzed").take(100),
                reason = json.optString("reason", "Verification complete.").take(240)
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Vision verification timed out", e)
            throw IllegalStateException("AI Vision check timed out after 60s. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Vision verification failed", e)
            throw e
        }
    }
}
