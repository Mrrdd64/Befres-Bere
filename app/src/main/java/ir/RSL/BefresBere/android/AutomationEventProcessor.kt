package ir.RSL.BefresBere.android

import android.content.Context
import androidx.work.*
import ir.RSL.BefresBere.core.integrationapi.*
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import ir.RSL.BefresBere.feature.ajan.PersistentOperationMonitor
import ir.RSL.BefresBere.feature.chaparkhane.*
import ir.RSL.BefresBere.feature.molazem.*
import org.json.JSONObject
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.TimeUnit

/** Single serialized consumer shared by the foreground listener and periodic background worker. */
object AutomationEventProcessor {
    private val mutex = Mutex()

    suspend fun processPending(context: Context) {
        mutex.lock()
        try {
            val client = IntegrationRuntime.get(context)
            val pending = client.pendingEvents()
            val repository = SharedPreferencesAutomationRepository(context)
            val engine = DefaultAutomationEngine(repository)
            val scheduler = createScheduler(context, client)
            pending.forEach { event ->
                engine.evaluate(AutomationInput(
                    eventId = event.id,
                    providerId = event.providerId,
                    eventType = event.type,
                    payloadJson = event.payload,
                    receivedAtEpochMillis = event.occurredAtEpochMillis,
                    connectionId = event.connectionId
                )).forEach { scheduler.enqueue(it) }
                client.acknowledgeEvents(setOf(event.id))
            }
            scheduleNext(context, scheduler)
        } finally {
            mutex.unlock()
        }
    }

    suspend fun processEvent(context: Context, event: IntegrationEvent) {
        mutex.lock()
        try {
            val client = IntegrationRuntime.get(context)
            val current = client.pendingEvents().firstOrNull { it.id == event.id } ?: return
            val engine = DefaultAutomationEngine(SharedPreferencesAutomationRepository(context))
            val scheduler = createScheduler(context, client)
            engine.evaluate(AutomationInput(
                eventId = current.id,
                providerId = current.providerId,
                eventType = current.type,
                payloadJson = current.payload,
                receivedAtEpochMillis = current.occurredAtEpochMillis,
                connectionId = current.connectionId
            )).forEach { scheduler.enqueue(it) }
            client.acknowledgeEvents(setOf(current.id))
            scheduleNext(context, scheduler)
        } finally {
            mutex.unlock()
        }
    }

    private fun createScheduler(context: Context, client: IntegrationClient): PersistentDispatchScheduler {
        val monitor = PersistentOperationMonitor(context)
        return PersistentDispatchScheduler(context, monitor, DispatchExecutor { request ->
            val result = client.execute(IntegrationAction(request.connectionId, request.method, request.body))
            DispatchExecutionResult(result.success, JSONObject().put("statusCode", result.statusCode ?: JSONObject.NULL).toString(), result.error)
        })
    }

    private suspend fun scheduleNext(context: Context, scheduler: PersistentDispatchScheduler) {
        val next = scheduler.pending().minOfOrNull { it.scheduledAtEpochMillis }
        if (next != null) scheduleDispatchWork(context, (next - System.currentTimeMillis()).coerceAtLeast(0L))
    }
}

internal fun scheduleAutomationEventWork(context: Context) {
    val request = PeriodicWorkRequestBuilder<AutomationEventWorker>(15, TimeUnit.MINUTES).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("molazem_event_consumer", ExistingPeriodicWorkPolicy.KEEP, request)
}

class AutomationEventWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = runCatching {
        AutomationEventProcessor.processPending(applicationContext)
    }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
}
