package ir.RSL.BefresBere.feature.molazem

import ir.RSL.BefresBere.core.orchestrationapi.AutomationDefinition
import ir.RSL.BefresBere.core.orchestrationapi.DispatchRequest

/** Molazem owns automation definitions and evaluates normalized incoming events. */
interface AutomationRepository {
    fun all(): List<AutomationDefinition>
    fun find(id: String): AutomationDefinition?
    fun save(definition: AutomationDefinition)
    fun delete(id: String)
}

data class AutomationInput(
    val eventId: String,
    val providerId: String,
    val eventType: String,
    val payloadJson: String,
    val receivedAtEpochMillis: Long,
    val connectionId: String? = null
)

interface AutomationEngine {
    fun evaluate(input: AutomationInput): List<DispatchRequest>
}
