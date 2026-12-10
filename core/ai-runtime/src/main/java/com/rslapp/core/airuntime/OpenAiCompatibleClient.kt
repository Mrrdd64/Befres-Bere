package com.rslapp.core.airuntime

import com.rslapp.core.aiapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Adapter for OpenAI Chat Completions-compatible providers and custom gateways. */
class OpenAiCompatibleClient(
    private val connectTimeoutMs: Int = 15000,
    private val readTimeoutMs: Int = 90000
) : AiClient {
    override suspend fun complete(
        provider: AiProviderConfig,
        apiKey: String,
        messages: List<AiMessage>,
        temperature: Double,
        maxTokens: Int?
    ): AiResponse = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API Key تنظیم نشده است." }
        require(messages.isNotEmpty()) { "حداقل یک پیام لازم است." }
        require(temperature in 0.0..2.0) { "Temperature باید بین ۰ تا ۲ باشد." }
        val base = provider.baseUrl.trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = connectTimeoutMs; readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val payload = JSONObject().apply {
                put("model", provider.modelId); put("temperature", temperature)
                put("messages", JSONArray().apply {
                    messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) }
                })
                if (maxTokens != null) put("max_tokens", maxTokens)
            }
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                    ?.takeIf { !it.isNullOrBlank() } ?: "HTTP $status"
                throw IllegalStateException("خطای سرویس هوش مصنوعی: $detail")
            }
            val root = JSONObject(body)
            val content = root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
            require(content.isNotBlank()) { "پاسخ مدل خالی بود." }
            val usage = root.optJSONObject("usage")
            AiResponse(
                content = content,
                model = root.optString("model").takeIf { it.isNotBlank() },
                usage = usage?.let { AiUsage(
                    promptTokens = if (it.has("prompt_tokens")) it.optInt("prompt_tokens") else null,
                    completionTokens = if (it.has("completion_tokens")) it.optInt("completion_tokens") else null,
                    totalTokens = if (it.has("total_tokens")) it.optInt("total_tokens") else null
                ) }
            )
        } finally { connection.disconnect() }
    }
}
