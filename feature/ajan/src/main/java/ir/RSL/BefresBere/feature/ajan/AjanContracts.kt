package ir.RSL.BefresBere.feature.ajan

import ir.RSL.BefresBere.core.orchestrationapi.DispatchEvent
import kotlinx.coroutines.flow.Flow

/** Ajan is a read-only monitoring surface over the shared operation stream. */
interface OperationMonitor {
    fun observeOperations(): Flow<DispatchEvent>
    suspend fun recentOperations(limit: Int = 100): List<DispatchEvent>
}
