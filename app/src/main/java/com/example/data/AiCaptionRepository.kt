package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AppLanguage
import com.example.model.NabdCategories
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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

private const val TAG = "AiCaptionRepo"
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

data class AiCaptionSuggestion(
    val caption: String,
    val hashtags: List<String>,
    val category: String,
    val moodNote: String
)

class AiCaptionRepository {

    private val captionSchema = Schema.obj(
        properties = mapOf(
            "caption" to Schema.string(description = "A catchy short Arabic video caption (max 120 chars)"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 relevant Arabic/English viral hashtags without # symbol"
            ),
            "category" to Schema.enumeration(
                values = NabdCategories.publishable,
                description = "Best matching Arabic category"
            ),
            "moodNote" to Schema.string(description = "Short 3-5 word Arabic mood summary")
        )
    )

    private fun captionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = captionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = captionConfig(ThinkingLevel.MINIMAL)
        )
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateSmartCaption(
        userHint: String,
        filterLabel: String,
        musicLabel: String,
        frameBitmap: Bitmap?,
        language: AppLanguage = AppLanguage.ARABIC
    ): Result<AiCaptionSuggestion> {
        return try {
            val isArabic = language == AppLanguage.ARABIC
            val promptText = if (isArabic) {
                buildString {
                    append("أنت خبير محتوى لمنصة فيديوهات قصيرة عربية اسمها واي توك (Y Tok). ")
                    append("اقترح وصفاً جذاباً وقصيراً باللغة العربية، مع 5 هاشتاجات مناسبة بدون علامة #، وأفضل تصنيف ومزاج قصير (3-5 كلمات بالعربية) للفيديو. ")
                    if (userHint.isNotBlank()) {
                        append("ملاحظة المبدع: $userHint. ")
                    }
                    append("الفلتر المطبق: $filterLabel. الموسيقى: $musicLabel.")
                }
            } else {
                buildString {
                    append("You are a social media content expert for a short-video platform called Y Tok. ")
                    append("Generate a catchy short English video caption (max 120 chars), 5 relevant English hashtags without the # symbol, the best matching category from the allowed enum values, and a short 3-5 word English moodNote. ")
                    if (userHint.isNotBlank()) {
                        append("Creator hint: $userHint. ")
                    }
                    append("Applied filter: $filterLabel. Soundtrack: $musicLabel.")
                }
            }

            val inputContent = content {
                if (frameBitmap != null) {
                    image(frameBitmap)
                }
                text(promptText)
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(
                    IllegalStateException(
                        if (isArabic) "لم يُرجع الذكاء الاصطناعي أي استجابة."
                        else "AI did not return any response."
                    )
                )
            }

            val json = JSONObject(jsonString)
            val fallbackCaption = if (isArabic) "لحظة إبداعية جديدة على واي توك" else "A fresh creative moment on Y Tok"
            val fallbackMood = if (isArabic) "إبداع شبابي" else "Creative vibe"
            val caption = json.optString("caption").take(250).ifBlank { fallbackCaption }
            val tagsArray = json.optJSONArray("hashtags")
            val hashtags = buildList {
                if (tagsArray != null) {
                    for (i in 0 until minOf(tagsArray.length(), 8)) {
                        val cleaned = tagsArray.optString(i).trim().removePrefix("#")
                        if (cleaned.isNotBlank()) add(cleaned)
                    }
                }
            }
            val rawCategory = json.optString("category")
            val category = if (rawCategory in NabdCategories.publishable) rawCategory else "سينمائي"
            val moodNote = json.optString("moodNote").ifBlank { fallbackMood }

            Result.success(
                AiCaptionSuggestion(
                    caption = caption,
                    hashtags = hashtags,
                    category = category,
                    moodNote = moodNote
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI caption generation timed out", e)
            val msg = if (language == AppLanguage.ARABIC) {
                "انتهت مهلة الاتصال بالذكاء الاصطناعي. حاول مجدداً."
            } else {
                "AI request timed out. Please try again."
            }
            Result.failure(IllegalStateException(msg))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI caption generation failed", e)
            Result.failure(e)
        }
    }
}
