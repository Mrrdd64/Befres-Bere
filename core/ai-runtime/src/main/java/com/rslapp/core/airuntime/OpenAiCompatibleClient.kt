package com.rslapp.core.airuntime

import com.rslapp.core.aiapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** OpenAI Chat Completions-compatible provider adapter with model discovery and image inputs. */
class OpenAiCompatibleClient(
    private val connectTimeoutMs: Int = 15000,
    private val readTimeoutMs: Int = 90000
) : AiClient {
    override suspend fun complete(
        provider: AiProvider, model: AiModel, messages: List<AiMessage>,
        temperature: Double, maxTokens: Int?
    ): AiResponse = withContext(Dispatchers.IO) {
        require(provider.apiKey.isNotBlank()) { "برای این Provider کلید API ثبت نشده است." }
        require(messages.isNotEmpty()) { "حداقل یک پیام لازم است." }
        val base = provider.baseUrl.trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val connection = openConnection(endpoint, provider.apiKey, "POST")
        try {
            val payload = JSONObject().apply {
                put("model", model.modelId)
                put("temperature", temperature)
                put("messages", JSONArray().apply { messages.forEach { put(messageJson(it)) } })
                if (maxTokens != null) put("max_tokens", maxTokens)
            }
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val root = readResponse(connection)
            val content = root.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content")
            require(content.isNotBlank()) { "پاسخ مدل خالی بود." }
            val usage = root.optJSONObject("usage")
            AiResponse(content, usage?.let {
                AiUsage(
                    if (it.has("prompt_tokens")) it.optInt("prompt_tokens") else null,
                    if (it.has("completion_tokens")) it.optInt("completion_tokens") else null,
                    if (it.has("total_tokens")) it.optInt("total_tokens") else null
                )
            }, root.optString("model").takeIf { it.isNotBlank() })
        } finally { connection.disconnect() }
    }

    override suspend fun discoverModels(provider: AiProvider): List<AiModel> = withContext(Dispatchers.IO) {
        require(provider.apiKey.isNotBlank()) { "ابتدا کلید API را ثبت کنید." }
        val root = provider.baseUrl.trimEnd('/').removeSuffix("/chat/completions").removeSuffix("/models")
        val connection = openConnection("$root/models", provider.apiKey, "GET")
        try {
            val response = readResponse(connection)
            val items = response.optJSONArray("data") ?: response.optJSONArray("models")
                ?: throw IllegalStateException("پاسخ سرویس فهرست مدل‌ها را ندارد.")
            (0 until items.length()).mapNotNull { index ->
                val item = items.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                AiModel(id, item.optString("name").takeIf { it.isNotBlank() } ?: id, id)
            }.distinctBy { it.modelId }.sortedBy { it.name.lowercase() }
        } finally { connection.disconnect() }
    }

    private fun messageJson(message: AiMessage): JSONObject {
        if (message.attachments.isEmpty()) return JSONObject()
            .put("role", message.role).put("content", message.content)
        val parts = JSONArray()
        if (message.content.isNotBlank()) parts.put(JSONObject().put("type", "text").put("text", message.content))
        message.attachments.forEach { attachment ->
            when {
                attachment.mimeType.startsWith("image/") && !attachment.base64Data.isNullOrBlank() -> {
                    val dataUrl = "data:" + attachment.mimeType + ";base64," + attachment.base64Data
                    parts.put(JSONObject().put("type", "image_url")
                        .put("image_url", JSONObject().put("url", dataUrl).put("detail", "auto")))
                }
                !attachment.textContent.isNullOrBlank() -> parts.put(JSONObject().put("type", "text")
                    .put("text", "\n\n[فایل پیوست: " + attachment.name + "]\n" + attachment.textContent))
                else -> throw IllegalArgumentException("محتوای فایل " + attachment.name + " قابل ارسال به این سرویس نیست.")
            }
        }
        return JSONObject().put("role", message.role).put("content", parts)
    }

    private fun openConnection(endpoint: String, apiKey: String, method: String) =
        (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Accept", "application/json")
            if (method == "POST") {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }

    private fun readResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val detail = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }
                .getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "HTTP $status"
            throw IllegalStateException("خطای سرویس هوش مصنوعی: $detail")
        }
        return JSONObject(body)
    }
}
