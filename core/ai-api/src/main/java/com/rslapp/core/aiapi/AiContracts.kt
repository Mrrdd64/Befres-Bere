package com.rslapp.core.aiapi

data class AiProviderConfig(val name: String, val baseUrl: String, val modelId: String) {
    init {
        require(name.isNotBlank()) { "Provider name is required" }
        require(modelId.isNotBlank()) { "Model ID is required" }
        require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://")) { "Provider URL must use HTTP or HTTPS" }
    }
}
data class AiMessage(val role: String, val content: String) {
    init { require(role in setOf("system", "user", "assistant")) }
}
data class AiUsage(val promptTokens: Int? = null, val completionTokens: Int? = null, val totalTokens: Int? = null)
data class AiResponse(val content: String, val usage: AiUsage? = null, val model: String? = null)

/** Shared provider-neutral entry point injected into feature modules. */
interface AiClient {
    suspend fun complete(
        provider: AiProviderConfig,
        apiKey: String,
        messages: List<AiMessage>,
        temperature: Double = 0.7,
        maxTokens: Int? = null
    ): AiResponse
}
