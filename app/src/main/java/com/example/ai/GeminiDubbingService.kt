package com.example.ai

import android.util.Log
import com.example.data.ScriptLanguage
import com.example.data.VocalWeight
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiDubbingService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 45_000L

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

data class SynthesizedAudioPayload(
    val bytes: ByteArray,
    val mimeType: String,
)

enum class ScriptTransformMode(val labelZh: String) {
    ZH_TO_UG("汉译维 (配音口语体)"),
    UG_TO_ZH("维译汉 (配音口语体)"),
    NORMALIZE_UYGHUR("维语数字/口语规范化"),
}

class GeminiDubbingService {

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are an expert bilingual pure Modern Uyghur (ساپ ئۇيغۇرچە) and Mandarin Chinese " +
                        "dubbing script editor. Always use authentic, pure Modern Uyghur vocabulary (for example, " +
                        "use ياخشىمۇسىز instead of Arabic loanword greetings, and avoid unnecessary Arabic/Persian loanwords). " +
                        "Preserve exact meaning, natural spoken cadence, and subtitle line breaks if present. " +
                        "Return ONLY the transformed script text with no extra commentary or markdown."
                )
            },
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are an expert bilingual pure Modern Uyghur (ساپ ئۇيغۇرچە) and Mandarin Chinese " +
                        "dubbing script editor. Always use authentic, pure Modern Uyghur vocabulary (for example, " +
                        "use ياخشىمۇسىز instead of Arabic loanword greetings, and avoid unnecessary Arabic/Persian loanwords). " +
                        "Preserve exact meaning, natural spoken cadence, and subtitle line breaks if present. " +
                        "Return ONLY the transformed script text with no extra commentary or markdown."
                )
            },
        )
    }

    private val ttsModelsCache = mutableMapOf<String, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun getTtsModel(voiceName: String): GenerativeModel =
        synchronized(ttsModelsCache) {
            ttsModelsCache.getOrPut(voiceName) {
                Firebase.ai.generativeModel(
                    modelName = "gemini-3.1-flash-tts-preview",
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(voice = Voice(voiceName))
                    },
                )
            }
        }

    suspend fun synthesizeSpeech(
        text: String,
        voiceName: String,
        vocalWeight: VocalWeight,
        language: ScriptLanguage,
        speedRatio: Float,
        pitchRatio: Float,
    ): SynthesizedAudioPayload {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "请输入要配音的文本" }

        val paceDesc = when {
            speedRatio <= 0.85f -> "slow, deliberate pacing"
            speedRatio >= 1.2f -> "brisk, energetic pacing"
            else -> "natural, steady pacing"
        }
        val pitchDesc = when {
            pitchRatio <= 0.9f -> "slightly lower pitch register"
            pitchRatio >= 1.1f -> "slightly brighter higher pitch register"
            else -> "natural pitch register"
        }
        val langDesc = when (language) {
            ScriptLanguage.UYGHUR -> "authentic Modern Uyghur (Central/Urumqi Uyghur pronunciation, NOT Arabic pronunciation)"
            ScriptLanguage.CHINESE -> "Mandarin Chinese"
            ScriptLanguage.BILINGUAL -> "bilingual Modern Uyghur (NOT Arabic accent) and Mandarin Chinese"
            ScriptLanguage.AUTO -> "the exact language of the script (using Modern Uyghur phonology for Uyghur script, NOT Arabic)"
        }

        val prompt = buildString {
            append("Speak the following script aloud verbatim in $langDesc ")
            append("with ${vocalWeight.directorPrompt}, $paceDesc, and $pitchDesc. ")
            append("Do not translate or add any words outside the script:\n\n")
            append(cleanText)
        }

        return try {
            withTimeout(TTS_TIMEOUT_MS) {
                val model = getTtsModel(voiceName)
                val response = model.generateContent(prompt)
                val audioPart = response.inlineDataParts.firstOrNull {
                    it.mimeType.startsWith("audio/", ignoreCase = true)
                } ?: response.inlineDataParts.firstOrNull()
                if (audioPart != null && audioPart.inlineData.isNotEmpty()) {
                    SynthesizedAudioPayload(
                        bytes = audioPart.inlineData,
                        mimeType = audioPart.mimeType,
                    )
                } else {
                    val textHint = response.text?.take(160).orEmpty()
                    throw IllegalStateException(
                        if (textHint.isNotBlank()) "模型未返回音频流：$textHint"
                        else "语音模型未返回有效音频数据，请稍后重试"
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "TTS synthesis timed out", e)
            throw IllegalStateException("云端配音生成超时，请分段或缩短文本后重试", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "TTS synthesis failed", e)
            throw e
        }
    }

    suspend fun transformScript(
        inputText: String,
        mode: ScriptTransformMode,
    ): String {
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "请先输入或导入文本" }

        val instruction = when (mode) {
            ScriptTransformMode.ZH_TO_UG ->
                "将以下内容翻译并润色为纯正、地道、现代口语化的维吾尔语（使用规范维吾尔文拼写，尽量使用纯正维吾尔语本土词汇如 ياخشىمۇسىز，减少不必要的阿拉伯语借词），适合语音配音朗读：\n\n$trimmed"
            ScriptTransformMode.UG_TO_ZH ->
                "将以下维吾尔语文本翻译并润色为自然流畅的汉语配音口播稿：\n\n$trimmed"
            ScriptTransformMode.NORMALIZE_UYGHUR ->
                "将以下维吾尔语或双语配音稿中的数字、年份、百分比、符号与缩写规范化为适合维吾尔语语音合成引擎直接朗读的纯正维吾尔语完整拼写形式（减少阿拉伯语借词，保留原有换行结构）：\n\n$trimmed"
        }

        return runTextWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(instruction).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val result = buffer.toString().trim()
            if (result.isBlank()) throw IllegalStateException("AI 未返回有效文本")
            result
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runTextWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryTextModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary text model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary text model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackTextModel) }
    }
}
