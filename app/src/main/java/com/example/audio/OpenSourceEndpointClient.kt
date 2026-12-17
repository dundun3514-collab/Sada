package com.example.audio

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class OpenSourceEndpointClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun synthesizeViaEndpoint(
        endpointUrl: String,
        text: String,
        bearerToken: String,
    ): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "请先在「开源音色」页配置有效的开源 TTS 推理接口 URL（如 Hugging Face / Gradio / Sherpa-ONNX HTTP 接口）"
        }

        val jsonPayload = if (cleanUrl.contains("/api/predict") || cleanUrl.contains("hf.space")) {
            JSONObject().put("data", JSONArray().put(text)).toString()
        } else {
            JSONObject().put("inputs", text).put("input", text).toString()
        }

        val requestBuilder = Request.Builder()
            .url(cleanUrl)
            .post(jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (bearerToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${bearerToken.trim()}")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val contentType = response.header("Content-Type").orEmpty()
            val bodyBytes = response.body?.bytes() ?: ByteArray(0)
            if (!response.isSuccessful) {
                val errPreview = bodyBytes.toString(Charsets.UTF_8).take(180)
                throw IllegalStateException("开源推理接口返回 HTTP ${response.code}：$errPreview")
            }

            if (contentType.contains("application/json", ignoreCase = true)) {
                val root = JSONObject(bodyBytes.toString(Charsets.UTF_8))
                val dataArr = root.optJSONArray("data")
                val base64Str = root.optString("audio")
                    .ifBlank { dataArr?.optString(0).orEmpty() }
                if (base64Str.startsWith("data:audio")) {
                    val b64 = base64Str.substringAfter("base64,")
                    return@withContext Base64.decode(b64, Base64.DEFAULT) to "audio/wav"
                } else if (base64Str.isNotBlank() && !base64Str.startsWith("/")) {
                    val decoded = runCatching { Base64.decode(base64Str, Base64.DEFAULT) }.getOrNull()
                    if (decoded != null && decoded.size > 44) {
                        return@withContext decoded to "audio/wav"
                    }
                }
                throw IllegalStateException("接口返回 JSON 但未包含可解析的音频流：$contentType")
            }

            if (bodyBytes.size < 44) {
                throw IllegalStateException("开源接口返回的音频数据过短")
            }
            bodyBytes to (contentType.ifBlank { "audio/wav" })
        }
    }
}
