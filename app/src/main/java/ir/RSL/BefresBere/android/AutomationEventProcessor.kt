package ir.RSL.BefresBere.android

import android.content.Context
import androidx.work.*
import ir.RSL.BefresBere.core.integrationapi.*
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import ir.RSL.BefresBere.feature.ajan.PersistentOperationMonitor
import ir.RSL.BefresBere.feature.chaparkhane.*
import ir.RSL.BefresBere.feature.molazem.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/** Single serialized consumer shared by the foreground listener and the periodic background worker. */
object AutomationEventProcessor {
    private val mutex = Mutex()

    suspend fun processPending(context: Context) = mutex.withLock {
        val client = IntegrationRuntime.get(context)
        val pending = client.pendingEvents()
        if (pending.isEmpty()) return@withLock
        val repository = SharedPreferencesAutomationRepository(context)
        val engine = DefaultAutomationEngine(repository)
        val monitor = PersistentOperationMonitor(context)
        val scheduler = PersistentDispatchScheduler(context, monitor, DispatchExecutor { request ->
            val result = client.execute(IntegrationAction(request.connectionId, request.method, request.body))
            DispatchExecutionResult(result.success, result.responseBody, result.error)
        })
        pending.forEach { event ->
            val requests = engine.evaluate(AutomationInput(event.id, event.providerId, event.type, event.payload, event.occurredAtEpochMillis))
            requests.forEach { scheduler.enqueue(it) }
            client.acknowledgeEvents(setOf(event.id))
        }
        val next = scheduler.pending().minOfOrNull { it.scheduledAtEpochMillis }
        if (next != null) scheduleDispatchWork(context, (next - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    suspend fun processEvent(context: Context, event: IntegrationEvent) = mutex.withLock {
        val client = IntegrationRuntime.get(context)
        // Re-check the durable inbox under the same lock to prevent duplicate execution with the periodic worker.
        val current = client.pendingEvents().firstOrNull { it.id == event.id } ?: return@withLock
        val repository = SharedPreferencesAutomationRepository(context)
        val engine = DefaultAutomationEngine(repository)
        val monitor = PersistentOperationMonitor(context)
        val scheduler = PersistentDispatchScheduler(context, monitor, DispatchExecutor { request ->
            val result = client.execute(IntegrationAction(request.connectionId, request.method, request.body))
            DispatchExecutionResult(result.success, result.responseBody, result.error)
        })
        engine.evaluate(AutomationInput(current.id, current.providerId, current.type, current.payload, current.occurredAtEpochMillis))
            .forEach { scheduler.enqueue(it) }
        client.acknowledgeEvents(setOf(current.id))
        val next = scheduler.pending().minOfOrNull { it.scheduledAtEpochMillis }
        if (next != null) scheduleDispatchWork(context, (next - System.currentTimeMillis()).coerceAtLeast(0L))
    }
}

internal fun scheduleAutomationEventWork(context: Context) {
    val request = PeriodicWorkRequestBuilder<AutomationEventWorker>(15, TimeUnit.MINUTES)
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "molazem_event_consumer", ExistingPeriodicWorkPolicy.KEEP, request
    )
}

class AutomationEventWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = runCatching {
        AutomationEventProcessor.processPending(applicationContext)
    }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
}
