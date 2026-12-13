package ir.RSL.BefresBere.core.orchestrationapi

import kotlinx.coroutines.flow.Flow

/** Cross-module contracts for the Molazem -> Chaparkhane -> Ajan workflow. */
data class AutomationTrigger(
    val providerId: String,
    val eventType: String,
    val filterJson: String = "{}",
    /** Optional account-level scope. Null means any connection for this provider. */
    val connectionId: String? = null
) {
    init { require(providerId.isNotBlank()); require(eventType.isNotBlank()) }
}

data class AutomationAction(
    val id: String,
    val connectionId: String,
    val method: String,
    val bodyTemplate: String = "{}"
) {
    init {
        require(id.isNotBlank())
        require(connectionId.isNotBlank())
        require(method.isNotBlank())
    }
}

data class AutomationDefinition(
    val id: String,
    val name: String,
    val trigger: AutomationTrigger,
    val actions: List<AutomationAction>,
    val enabled: Boolean = true,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(actions.isNotEmpty()) { "An automation must contain at least one action." }
        require(actions.map { it.id }.distinct().size == actions.size) {
            "Automation action ids must be unique."
        }
    }
}

data class DispatchRequest(
    val id: String,
    val automationId: String,
    val actionId: String,
    val connectionId: String,
    val method: String,
    val body: String,
    val scheduledAtEpochMillis: Long,
    val correlationId: String
) {
    init {
        require(id.isNotBlank())
        require(automationId.isNotBlank())
        require(actionId.isNotBlank())
        require(connectionId.isNotBlank())
        require(method.isNotBlank())
        require(correlationId.isNotBlank())
    }
}

enum class DispatchState { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

data class DispatchEvent(
    val id: String,
    val dispatchId: String,
    val automationId: String,
    val connectionId: String,
    val state: DispatchState,
    val occurredAtEpochMillis: Long,
    val detailsJson: String = "{}",
    val correlationId: String
) {
    init {
        require(id.isNotBlank())
        require(dispatchId.isNotBlank())
        require(correlationId.isNotBlank())
    }
}

/** Append-only operation stream consumed by Ajan. */
interface OperationEventSink {
    suspend fun append(event: DispatchEvent)
}

/** Read-only view exposed to Ajan. */
interface OperationEventSource {
    fun observe(): Flow<DispatchEvent>
    suspend fun recent(limit: Int): List<DispatchEvent>
}
