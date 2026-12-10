package com.rslapp.core.aiapi

data class AiModel(
    val id: String,
    val name: String,
    val modelId: String
) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && modelId.isNotBlank())
    }
}

data class AiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val models: List<AiModel>,
    val selectedModelId: String? = null
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://"))
    }
    fun selectedModel(): AiModel? = models.firstOrNull { it.id == selectedModelId } ?: models.firstOrNull()
}

data class AiMessage(val role: String, val content: String) {
    init { require(role in setOf("system", "user", "assistant")) }
}
data class AiUsage(val promptTokens: Int? = null, val completionTokens: Int? = null, val totalTokens: Int? = null)
data class AiResponse(val content: String, val usage: AiUsage? = null, val model: String? = null)

/** Shared provider/model-agnostic AI entry point injected into feature modules. */
interface AiClient {
    suspend fun complete(
        provider: AiProvider,
        model: AiModel,
        messages: List<AiMessage>,
        temperature: Double = 0.7,
        maxTokens: Int? = null
    ): AiResponse
}
