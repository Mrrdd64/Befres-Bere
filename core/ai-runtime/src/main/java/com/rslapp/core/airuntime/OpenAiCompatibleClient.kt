package ir.RSL.BefresBere.core.airuntime

import ir.RSL.BefresBere.core.aiapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Protocol router for OpenAI Chat Completions, Anthropic Messages and Gemini generateContent.
 * Base URL means the API root: OpenAI normally ends in /v1, Anthropic in /v1,
 * and Gemini in /v1beta. Provider-specific authentication is applied here.
 */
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
        when (provider.protocol) {
            AiProtocol.OPENAI_CHAT_COMPLETIONS -> completeOpenAi(provider, model, messages, temperature, maxTokens)
            AiProtocol.ANTHROPIC_MESSAGES -> completeAnthropic(provider, model, messages, temperature, maxTokens)
            AiProtocol.GEMINI_GENERATE_CONTENT -> completeGemini(provider, model, messages, temperature, maxTokens)
        }
    }

    override suspend fun discoverModels(provider: AiProvider): List<AiModel> = withContext(Dispatchers.IO) {
        require(provider.apiKey.isNotBlank()) { "ابتدا کلید API را ثبت کنید." }
        when (provider.protocol) {
            AiProtocol.OPENAI_CHAT_COMPLETIONS -> discoverOpenAi(provider)
            AiProtocol.ANTHROPIC_MESSAGES -> discoverAnthropic(provider)
            AiProtocol.GEMINI_GENERATE_CONTENT -> discoverGemini(provider)
        }
    }

    private fun completeOpenAi(p: AiProvider, m: AiModel, messages: List<AiMessage>, temperature: Double, maxTokens: Int?): AiResponse {
        val base = p.baseUrl.trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val connection = connection(endpoint, p, "POST")
        try {
            val payload = JSONObject().apply {
                put("model", m.modelId)
                put("temperature", temperature)
                put("messages", JSONArray().apply { messages.forEach { put(openAiMessage(it)) } })
                if (maxTokens != null) put("max_tokens", maxTokens)
            }
            write(connection, payload)
            val root = readResponse(connection)
            val content = root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
            require(content.isNotBlank()) { "پاسخ مدل خالی بود." }
            return AiResponse(content, openAiUsage(root.optJSONObject("usage")), root.optString("model").takeIf { it.isNotBlank() })
        } finally { connection.disconnect() }
    }

    private fun discoverOpenAi(p: AiProvider): List<AiModel> {
        val root = p.baseUrl.trimEnd('/').removeSuffix("/chat/completions").removeSuffix("/models")
        val connection = connection("$root/models", p, "GET")
        try {
            val response = readResponse(connection)
            val items = response.optJSONArray("data") ?: response.optJSONArray("models")
                ?: throw IllegalStateException("پاسخ سرویس فهرست مدل‌ها را ندارد.")
            return (0 until items.length()).mapNotNull { i ->
                val item = items.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val architecture = item.optJSONObject("architecture")
                val modalities = architecture?.optJSONArray("input_modalities") ?: JSONArray()
                val supportsVision = (0 until modalities.length()).any { modalities.optString(it).equals("image", true) }
                val parameters = item.optJSONArray("supported_parameters") ?: JSONArray()
                val supportsTools = (0 until parameters.length()).any {
                    parameters.optString(it) in setOf("tools", "tool_choice", "functions", "function_call")
                }
                val contextWindow = item.optInt("context_length", -1).takeIf { it > 0 }
                AiModel(id, item.optString("name").takeIf { it.isNotBlank() } ?: id, id,
                    supportsVision, supportsTools, contextWindow)
            }.distinctBy { it.modelId }.sortedBy { it.name.lowercase() }
        } finally { connection.disconnect() }
    }

    private fun completeAnthropic(p: AiProvider, m: AiModel, messages: List<AiMessage>, temperature: Double, maxTokens: Int?): AiResponse {
        val endpoint = p.baseUrl.trimEnd('/').removeSuffix("/messages") + "/messages"
        val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }.takeIf { it.isNotBlank() }
        val payload = JSONObject().apply {
            put("model", m.modelId)
            put("max_tokens", maxTokens ?: 1024)
            put("temperature", temperature)
            if (system != null) put("system", system)
            put("messages", JSONArray().apply {
                messages.filter { it.role != "system" }.forEach { put(anthropicMessage(it)) }
            })
        }
        val connection = connection(endpoint, p, "POST")
        try {
            write(connection, payload)
            val root = readResponse(connection)
            val blocks = root.optJSONArray("content") ?: JSONArray()
            val content = (0 until blocks.length()).mapNotNull { blocks.optJSONObject(it)?.optString("text") }
                .filter { it.isNotBlank() }.joinToString("\n")
            require(content.isNotBlank()) { "پاسخ متنی از Anthropic دریافت نشد." }
            val usage = root.optJSONObject("usage")
            return AiResponse(content, usage?.let {
                val input = it.optInt("input_tokens", -1).takeIf { n -> n >= 0 }
                val output = it.optInt("output_tokens", -1).takeIf { n -> n >= 0 }
                AiUsage(input, output, if (input != null && output != null) input + output else null)
            }, root.optString("model").takeIf { it.isNotBlank() })
        } finally { connection.disconnect() }
    }

    private fun discoverAnthropic(p: AiProvider): List<AiModel> {
        val root = p.baseUrl.trimEnd('/').removeSuffix("/messages").removeSuffix("/models")
        val connection = connection("$root/models?limit=100", p, "GET")
        try {
            val response = readResponse(connection)
            val items = response.optJSONArray("data") ?: throw IllegalStateException("این نسخه API فهرست مدل‌های Anthropic را برنگرداند.")
            return (0 until items.length()).mapNotNull { i ->
                val item = items.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                AiModel(id, item.optString("display_name").takeIf { it.isNotBlank() } ?: id, id)
            }.distinctBy { it.modelId }.sortedBy { it.name.lowercase() }
        } finally { connection.disconnect() }
    }

    private fun completeGemini(p: AiProvider, m: AiModel, messages: List<AiMessage>, temperature: Double, maxTokens: Int?): AiResponse {
        val base = p.baseUrl.trimEnd('/').removeSuffix("/models")
        val endpoint = "$base/models/${m.modelId.removePrefix("models/")}:generateContent?key=${enc(p.apiKey)}"
        val system = messages.filter { it.role == "system" }.joinToString("\n\n") { it.content }.takeIf { it.isNotBlank() }
        val payload = JSONObject().apply {
            if (system != null) put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            put("contents", JSONArray().apply {
                messages.filter { it.role != "system" }.forEach { msg ->
                    put(JSONObject().put("role", if (msg.role == "assistant") "model" else "user")
                        .put("parts", geminiParts(msg)))
                }
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature)
                if (maxTokens != null) put("maxOutputTokens", maxTokens)
            })
        }
        val connection = connection(endpoint, p, "POST")
        try {
            write(connection, payload)
            val root = readResponse(connection)
            val candidates = root.optJSONArray("candidates") ?: JSONArray()
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
            val content = (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text") }
                .filter { it.isNotBlank() }.joinToString("\n")
            require(content.isNotBlank()) { "پاسخ متنی از Gemini دریافت نشد." }
            val usage = root.optJSONObject("usageMetadata")
            return AiResponse(content, usage?.let {
                val input = it.optInt("promptTokenCount", -1).takeIf { n -> n >= 0 }
                val output = it.optInt("candidatesTokenCount", -1).takeIf { n -> n >= 0 }
                val total = it.optInt("totalTokenCount", -1).takeIf { n -> n >= 0 }
                AiUsage(input, output, total)
            }, m.modelId)
        } finally { connection.disconnect() }
    }

    private fun discoverGemini(p: AiProvider): List<AiModel> {
        val base = p.baseUrl.trimEnd('/').removeSuffix("/models")
        val connection = connection("$base/models?key=${enc(p.apiKey)}", p, "GET")
        try {
            val response = readResponse(connection)
            val items = response.optJSONArray("models") ?: throw IllegalStateException("پاسخ Gemini فهرست مدل‌ها را ندارد.")
            return (0 until items.length()).mapNotNull { i ->
                val item = items.optJSONObject(i) ?: return@mapNotNull null
                val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                val supportsGenerate = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                if (!supportsGenerate) return@mapNotNull null
                val id = item.optString("name").removePrefix("models/").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                AiModel(id, item.optString("displayName").takeIf { it.isNotBlank() } ?: id, id)
            }.distinctBy { it.modelId }.sortedBy { it.name.lowercase() }
        } finally { connection.disconnect() }
    }

    private fun openAiMessage(message: AiMessage): JSONObject {
        if (message.attachments.isEmpty()) return JSONObject().put("role", message.role).put("content", message.content)
        val parts = JSONArray()
        if (message.content.isNotBlank()) parts.put(JSONObject().put("type", "text").put("text", message.content))
        message.attachments.forEach { a ->
            when {
                a.mimeType.startsWith("image/") && !a.base64Data.isNullOrBlank() -> {
                    val data = "data:" + a.mimeType + ";base64," + a.base64Data
                    parts.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", data).put("detail", "auto")))
                }
                !a.textContent.isNullOrBlank() -> parts.put(JSONObject().put("type", "text").put("text", "\n\n[فایل پیوست: " + a.name + "]\n" + a.textContent))
                else -> throw IllegalArgumentException("محتوای فایل " + a.name + " قابل ارسال نیست.")
            }
        }
        return JSONObject().put("role", message.role).put("content", parts)
    }

    private fun anthropicMessage(message: AiMessage): JSONObject {
        val parts = JSONArray()
        if (message.content.isNotBlank()) parts.put(JSONObject().put("type", "text").put("text", message.content))
        message.attachments.forEach { a ->
            when {
                a.mimeType.startsWith("image/") && !a.base64Data.isNullOrBlank() -> parts.put(
                    JSONObject().put("type", "image").put("source", JSONObject()
                        .put("type", "base64").put("media_type", a.mimeType).put("data", a.base64Data))
                )
                !a.textContent.isNullOrBlank() -> parts.put(JSONObject().put("type", "text")
                    .put("text", "[فایل پیوست: " + a.name + "]\n" + a.textContent))
                else -> throw IllegalArgumentException("محتوای فایل " + a.name + " قابل ارسال نیست.")
            }
        }
        return JSONObject().put("role", message.role).put("content", parts)
    }

    private fun geminiParts(message: AiMessage): JSONArray = JSONArray().apply {
        if (message.content.isNotBlank()) put(JSONObject().put("text", message.content))
        message.attachments.forEach { a ->
            when {
                a.mimeType.startsWith("image/") && !a.base64Data.isNullOrBlank() ->
                    put(JSONObject().put("inlineData", JSONObject().put("mimeType", a.mimeType).put("data", a.base64Data)))
                !a.textContent.isNullOrBlank() ->
                    put(JSONObject().put("text", "[فایل پیوست: " + a.name + "]\n" + a.textContent))
                else -> throw IllegalArgumentException("محتوای فایل " + a.name + " قابل ارسال نیست.")
            }
        }
    }

    private fun connection(endpoint: String, p: AiProvider, method: String): HttpURLConnection {
        val requestUrl = URL(endpoint)
        require(requestUrl.protocol.equals("https", ignoreCase = true) && requestUrl.host.isNotBlank()) {
            "برای محافظت از کلید API فقط اتصال HTTPS مجاز است."
        }
        return (requestUrl.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            when (p.protocol) {
                AiProtocol.OPENAI_CHAT_COMPLETIONS -> setRequestProperty("Authorization", "Bearer ${p.apiKey}")
                AiProtocol.ANTHROPIC_MESSAGES -> {
                    setRequestProperty("x-api-key", p.apiKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
                AiProtocol.GEMINI_GENERATE_CONTENT -> Unit
            }
            if (method == "POST") {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
    }

    private fun write(connection: HttpURLConnection, payload: JSONObject) {
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
    }

    private fun readResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val detail = runCatching {
                val root = JSONObject(body)
                root.optJSONObject("error")?.optString("message")
                    ?: root.optString("message").takeIf { it.isNotBlank() }
                    ?: root.optJSONObject("error")?.optString("type")
            }.getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "HTTP $status"
            throw IllegalStateException("خطای سرویس هوش مصنوعی: $detail")
        }
        return JSONObject(body)
    }

    private fun openAiUsage(usage: JSONObject?): AiUsage? = usage?.let {
        AiUsage(
            it.optInt("prompt_tokens", -1).takeIf { n -> n >= 0 },
            it.optInt("completion_tokens", -1).takeIf { n -> n >= 0 },
            it.optInt("total_tokens", -1).takeIf { n -> n >= 0 }
        )
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
