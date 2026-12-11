package ir.RSL.BefresBere.feature.chaparkhane

import ir.RSL.BefresBere.core.orchestrationapi.DispatchRequest

/** Chaparkhane owns persistence, timing, retries and dispatch execution. */
interface DispatchScheduler {
    suspend fun enqueue(request: DispatchRequest)
    suspend fun cancel(dispatchId: String)
    suspend fun pending(): List<DispatchRequest>
}
