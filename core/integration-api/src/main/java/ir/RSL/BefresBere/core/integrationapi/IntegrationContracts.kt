package ir.RSL.BefresBere.core.integrationapi

import kotlinx.coroutines.flow.Flow

enum class IntegrationCapability {
    OUTBOUND_ACTIONS,
    INBOUND_EVENTS,
    MULTIPLE_CONNECTIONS
}

enum class IntegrationAuthType {
    NONE,
    BEARER,
    API_KEY
}

data class IntegrationConnection(
    val id: String,
    val providerId: String,
    val name: String,
    val baseUrl: String,
    val method: String = "GET",
    val authType: IntegrationAuthType = IntegrationAuthType.NONE,
    val secret: String = "",
    val apiKeyHeader: String = "X-API-Key",
    val headersJson: String = "{}",
    val bodyTemplate: String = "{}",
    val enabled: Boolean = true
)

data class IntegrationAction(
    val connectionId: String,
    val method: String? = null,
    val body: String? = null
)

data class IntegrationActionResult(
    val success: Boolean,
    val statusCode: Int? = null,
    val responseBody: String = "",
    val error: String? = null
)

data class IntegrationEvent(
    val id: String,
    val connectionId: String?,
    val providerId: String,
    val type: String,
    val payload: String,
    val occurredAtEpochMillis: Long
)

/**
 * Stable internal API. Feature modules depend on this contract, never on a
 * provider's HTTP protocol or implementation details.
 */
interface IntegrationClient {
    fun connections(): List<IntegrationConnection>
    fun saveConnection(connection: IntegrationConnection)
    fun deleteConnection(connectionId: String)
    suspend fun execute(action: IntegrationAction): IntegrationActionResult
    fun observeEvents(): Flow<IntegrationEvent>
    fun publishEvent(event: IntegrationEvent)
}

interface IntegrationProvider {
    val id: String
    val capabilities: Set<IntegrationCapability>
    suspend fun execute(
        connection: IntegrationConnection,
        action: IntegrationAction
    ): IntegrationActionResult
}
