package ir.RSL.BefresBere.core.aiapi

enum class AiProtocol {
    OPENAI_CHAT_COMPLETIONS,
    ANTHROPIC_MESSAGES,
    GEMINI_GENERATE_CONTENT
}

data class AiModel(
    val id: String,
    val name: String,
    val modelId: String,
    /** Explicit capability overrides; discovery never pretends these are guaranteed. */
    val supportsVision: Boolean = false,
    val supportsTools: Boolean = false,
    val contextWindow: Int? = null
) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && modelId.isNotBlank())
        require(contextWindow == null || contextWindow > 0)
    }
}

data class AiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val models: List<AiModel>,
    val selectedModelId: String? = null,
    val protocol: AiProtocol = AiProtocol.OPENAI_CHAT_COMPLETIONS
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://"))
    }
    fun selectedModel(): AiModel? = models.firstOrNull { it.id == selectedModelId } ?: models.firstOrNull()
}

data class AiAttachment(
    val name: String,
    val mimeType: String,
    val base64Data: String? = null,
    val textContent: String? = null
)

data class AiMessage(
    val role: String,
    val content: String,
    val attachments: List<AiAttachment> = emptyList()
) {
    init { require(role in setOf("system", "user", "assistant")) }
}

data class AiUsage(
    val promptTokens: Int? = null,
    val completionTokens: Int? = null,
    val totalTokens: Int? = null
)

data class AiResponse(val content: String, val usage: AiUsage? = null, val model: String? = null)

interface AiClient {
    suspend fun complete(
        provider: AiProvider,
        model: AiModel,
        messages: List<AiMessage>,
        temperature: Double = 0.7,
        maxTokens: Int? = null
    ): AiResponse

    suspend fun discoverModels(provider: AiProvider): List<AiModel> {
        throw UnsupportedOperationException("Model discovery is not supported by this provider adapter.")
    }
}
