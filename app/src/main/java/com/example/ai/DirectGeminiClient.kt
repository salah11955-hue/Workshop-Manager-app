package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class DirectGeminiApiException(
    val httpCode: Int,
    val apiStatus: String,
    message: String
) : Exception(message)

data class VerifiedKeyResult(
    val activeModel: String,
    val availableModels: List<String>
)

object DirectGeminiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val DEFAULT_MODEL_CANDIDATES = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-2.5-pro",
        "gemini-4-hydrogen"
    )

    private val PREFERRED_RANK = listOf(
        "gemini-2.5-flash",
        "gemini-3.8-flash",
        "gemini-3-flash-preview",
        "gemini-2.5-flash-lite",
        "gemini-3.5-flash-lite",
        "gemini-2.0-flash",
        "gemini-2.5-pro",
        "gemini-4-hydrogen"
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    suspend fun verifyApiKeyAndDetectModel(apiKey: String): Result<VerifiedKeyResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanKey = apiKey.trim()
                require(cleanKey.isNotBlank()) { "أدخل مفتاح Gemini API أولاً." }

                val request = Request.Builder()
                    .url("$BASE_URL/models?pageSize=50")
                    .header("x-goog-api-key", cleanKey)
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw parseErrorResponse(response.code, rawBody)
                    }
                    val available = extractGenerateModelsFromJson(rawBody)
                    val best = pickBestModel(available)
                    VerifiedKeyResult(
                        activeModel = best,
                        availableModels = available
                    )
                }
            }
        }

    suspend fun generateStructuredPlanJson(
        apiKey: String,
        preferredModel: String?,
        systemInstruction: String,
        prompt: String,
        schemaJson: JSONObject
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotBlank()) { "مفتاح Gemini API غير موجود." }

        val candidates = buildCandidateModels(preferredModel)
        var lastError: Exception? = null

        for (modelId in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val bodyJson = buildGenerateContentRequestBody(
                    systemInstruction = systemInstruction,
                    contents = listOf(
                        "user" to listOf(JSONObject().put("text", prompt))
                    ),
                    responseMimeType = "application/json",
                    responseSchema = schemaJson,
                    maxOutputTokens = 4096
                )
                val request = Request.Builder()
                    .url("$BASE_URL/models/$modelId:generateContent")
                    .header("x-goog-api-key", cleanKey)
                    .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiErr = parseErrorResponse(response.code, rawBody)
                        if (shouldFailoverToNextModel(apiErr)) {
                            lastError = apiErr
                            return@use
                        }
                        throw apiErr
                    }
                    val extracted = extractTextFromResponseJson(rawBody)
                    if (extracted.isNotBlank()) {
                        return@withContext extracted
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: DirectGeminiApiException) {
                if (!shouldFailoverToNextModel(e)) throw e
                lastError = e
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("تعذر الحصول على رد من Gemini API.")
    }

    suspend fun streamChatWithOptionalImage(
        apiKey: String,
        preferredModel: String?,
        systemInstruction: String,
        history: List<Pair<String, String>>,
        userText: String,
        bitmap: Bitmap?,
        onChunk: suspend (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotBlank()) { "مفتاح Gemini API غير موجود." }

        val userParts = buildList {
            if (bitmap != null) {
                val base64 = encodeBitmapAsBase64Jpeg(bitmap)
                add(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", base64)
                    )
                )
            }
            add(JSONObject().put("text", userText))
        }

        val contents = buildList {
            history.forEach { (role, text) ->
                add(role to listOf(JSONObject().put("text", text)))
            }
            add("user" to userParts)
        }

        val candidates = buildCandidateModels(preferredModel)
        var lastError: Exception? = null

        for (modelId in candidates) {
            currentCoroutineContext().ensureActive()
            val accumulated = StringBuilder()
            try {
                val bodyJson = buildGenerateContentRequestBody(
                    systemInstruction = systemInstruction,
                    contents = contents,
                    responseMimeType = null,
                    responseSchema = null,
                    maxOutputTokens = 4096
                )
                val request = Request.Builder()
                    .url("$BASE_URL/models/$modelId:streamGenerateContent?alt=sse")
                    .header("x-goog-api-key", cleanKey)
                    .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val rawError = response.body?.string().orEmpty()
                        val apiErr = parseErrorResponse(response.code, rawError)
                        if (shouldFailoverToNextModel(apiErr)) {
                            lastError = apiErr
                            return@use
                        }
                        throw apiErr
                    }

                    val source = response.body?.source() ?: throw IOException("استجابة فارغة من الخادم")
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        if (!line.startsWith("data:")) continue
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isBlank() || payload == "[DONE]") continue
                        val delta = extractTextFromResponseJson(payload)
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            onChunk(delta)
                        }
                    }
                }
                if (accumulated.isNotBlank()) {
                    return@withContext accumulated.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: DirectGeminiApiException) {
                if (accumulated.isNotEmpty() || !shouldFailoverToNextModel(e)) throw e
                lastError = e
            } catch (e: IOException) {
                if (accumulated.isNotEmpty()) return@withContext accumulated.toString()
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("تعذر الحصول على رد من Gemini API.")
    }

    internal fun buildCandidateModels(preferredModel: String?): List<String> =
        (listOfNotNull(preferredModel?.trim()?.takeIf { it.isNotBlank() }) + DEFAULT_MODEL_CANDIDATES)
            .distinct()

    internal fun extractGenerateModelsFromJson(rawJson: String): List<String> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("models") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fullName = obj.optString("name").trim()
                val shortName = fullName.removePrefix("models/")
                val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGenerate = false
                for (m in 0 until methods.length()) {
                    if (methods.optString(m) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
                if (!supportsGenerate || shortName.isBlank()) continue
                val lower = shortName.lowercase()
                if ("embedding" in lower || "imagen" in lower || "veo" in lower ||
                    "tts" in lower || "aqa" in lower || "robotics" in lower ||
                    "computer-use" in lower || "native-audio" in lower || "-image" in lower
                ) {
                    continue
                }
                if ("gemini" in lower) {
                    add(shortName)
                }
            }
        }
    }

    internal fun pickBestModel(available: List<String>): String {
        if (available.isEmpty()) return DEFAULT_MODEL_CANDIDATES.first()
        for (preferred in PREFERRED_RANK) {
            val match = available.firstOrNull { it.equals(preferred, ignoreCase = true) }
            if (match != null) return match
        }
        return available.firstOrNull { "flash" in it.lowercase() }
            ?: available.firstOrNull { "pro" in it.lowercase() }
            ?: available.first()
    }

    internal fun buildGenerateContentRequestBody(
        systemInstruction: String,
        contents: List<Pair<String, List<JSONObject>>>,
        responseMimeType: String?,
        responseSchema: JSONObject?,
        maxOutputTokens: Int
    ): JSONObject {
        val root = JSONObject()
        if (systemInstruction.isNotBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
        }
        val contentsArr = JSONArray()
        contents.forEach { (role, parts) ->
            val partsArr = JSONArray()
            parts.forEach { partsArr.put(it) }
            contentsArr.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", partsArr)
            )
        }
        root.put("contents", contentsArr)

        val genConfig = JSONObject().put("maxOutputTokens", maxOutputTokens)
        if (!responseMimeType.isNullOrBlank()) {
            genConfig.put("responseMimeType", responseMimeType)
        }
        if (responseSchema != null) {
            genConfig.put("responseSchema", responseSchema)
        }
        root.put("generationConfig", genConfig)
        return root
    }

    internal fun extractTextFromResponseJson(rawJson: String): String {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return ""
        val candidates = root.optJSONArray("candidates") ?: return ""
        val first = candidates.optJSONObject(0) ?: return ""
        val content = first.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        return sb.toString()
    }

    internal fun parseErrorResponse(httpCode: Int, rawBody: String): DirectGeminiApiException {
        val root = runCatching { JSONObject(rawBody) }.getOrNull()
        val errorObj = root?.optJSONObject("error")
        val status = errorObj?.optString("status").orEmpty()
        val msg = errorObj?.optString("message").orEmpty().ifBlank { rawBody.take(240) }
        return DirectGeminiApiException(
            httpCode = httpCode,
            apiStatus = status,
            message = msg.ifBlank { "HTTP $httpCode" }
        )
    }

    private fun shouldFailoverToNextModel(err: DirectGeminiApiException): Boolean {
        val lower = "${err.apiStatus} ${err.message}".lowercase()
        if ("api key" in lower || "api_key" in lower || "permission_denied" in lower || err.httpCode == 401 || err.httpCode == 403) {
            return false
        }
        return err.httpCode == 404 || err.httpCode == 429 || err.httpCode == 503 || err.httpCode == 504 ||
            "not found" in lower || "not supported" in lower
    }

    private fun encodeBitmapAsBase64Jpeg(bitmap: Bitmap): String {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }
}
