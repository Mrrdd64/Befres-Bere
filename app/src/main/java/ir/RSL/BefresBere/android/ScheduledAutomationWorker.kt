package ir.RSL.BefresBere.android

import android.content.Context
import androidx.work.*
import ir.RSL.BefresBere.core.integrationapi.IntegrationAction
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import ir.RSL.BefresBere.core.orchestrationapi.*
import ir.RSL.BefresBere.feature.ajan.PersistentOperationMonitor
import ir.RSL.BefresBere.feature.chaparkhane.*
import ir.RSL.BefresBere.feature.molazem.*
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private const val KEY_AUTOMATION_ID = "molazem_automation_id"
private const val KEY_OCCURRENCE_AT = "molazem_occurrence_at"

internal fun scheduleAutomationDefinition(context: Context, automationId: String, definition: AutomationDefinition?) {
    if (definition == null || !definition.enabled || definition.kind != AutomationKind.SCHEDULED || definition.schedule == null) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(automationId))
        return
    }
    enqueueNextOccurrence(context, definition, ExistingWorkPolicy.REPLACE)
}

internal fun reconcileScheduledAutomations(context: Context, repository: AutomationRepository) {
    repository.all().forEach { definition ->
        if (definition.enabled && definition.kind == AutomationKind.SCHEDULED && definition.schedule != null) {
            enqueueNextOccurrence(context, definition, ExistingWorkPolicy.KEEP)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(workName(definition.id))
        }
    }
}

private fun enqueueNextOccurrence(context: Context, definition: AutomationDefinition, policy: ExistingWorkPolicy) {
    val schedule = definition.schedule ?: return
    val now = System.currentTimeMillis()
    val next = nextOccurrenceAfter(schedule, now)
    val request = OneTimeWorkRequestBuilder<ScheduledAutomationWorker>()
        .setInputData(workDataOf(KEY_AUTOMATION_ID to definition.id, KEY_OCCURRENCE_AT to next))
        .setInitialDelay((next - now).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(workName(definition.id), policy, request)
}

private fun workName(id: String) = "molazem_scheduled_" + id

internal fun nextOccurrenceAfter(schedule: AutomationSchedule, afterEpochMillis: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long {
    val now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(afterEpochMillis), zone)
    val candidate = when (schedule.frequency) {
        ScheduleFrequency.HOURLY -> {
            val currentHour = now.withMinute(schedule.minute).withSecond(0).withNano(0)
            if (currentHour.isAfter(now)) currentHour else currentHour.plusHours(1)
        }
        ScheduleFrequency.DAILY -> {
            val today = now.withHour(schedule.hour).withMinute(schedule.minute).withSecond(0).withNano(0)
            if (today.isAfter(now)) today else today.plusDays(1)
        }
        ScheduleFrequency.WEEKLY -> {
            val targetDay = DayOfWeek.of(schedule.dayOfWeek)
            val offset = (targetDay.value - now.dayOfWeek.value + 7) % 7
            val thisWeek = now.plusDays(offset.toLong()).withHour(schedule.hour).withMinute(schedule.minute).withSecond(0).withNano(0)
            if (thisWeek.isAfter(now)) thisWeek else thisWeek.plusWeeks(1)
        }
        ScheduleFrequency.MONTHLY -> {
            fun inMonth(month: YearMonth): ZonedDateTime {
                val day = schedule.dayOfMonth.coerceAtMost(month.lengthOfMonth())
                return month.atDay(day).atTime(schedule.hour, schedule.minute).atZone(zone)
            }
            val thisMonth = inMonth(YearMonth.from(now))
            if (thisMonth.isAfter(now)) thisMonth else inMonth(YearMonth.from(now).plusMonths(1))
        }
    }
    return candidate.toInstant().toEpochMilli()
}

class ScheduledAutomationWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = runCatching {
        val automationId = inputData.getString(KEY_AUTOMATION_ID) ?: return Result.success()
        val occurrenceAt = inputData.getLong(KEY_OCCURRENCE_AT, 0L).takeIf { it > 0L } ?: System.currentTimeMillis()
        val repository = SharedPreferencesAutomationRepository(applicationContext)
        val definition = repository.find(automationId)
        if (definition == null || !definition.enabled || definition.kind != AutomationKind.SCHEDULED || definition.schedule == null) {
            WorkManager.getInstance(applicationContext).cancelUniqueWork(workName(automationId))
            return Result.success()
        }

        val schedule = definition.schedule ?: return Result.success()
        val client = IntegrationRuntime.get(applicationContext)
        val monitor = PersistentOperationMonitor(applicationContext)
        val scheduler = PersistentDispatchScheduler(applicationContext, monitor, DispatchExecutor { request ->
            val result = client.execute(IntegrationAction(request.connectionId, request.method, request.body))
            DispatchExecutionResult(result.success, JSONObject().put("statusCode", result.statusCode ?: JSONObject.NULL).toString(), result.error)
        })
        val eventId = "schedule:" + definition.id + ":" + occurrenceAt
        val engine = DefaultAutomationEngine(repository)
        val payload = JSONObject()
            .put("automationId", definition.id)
            .put("automationName", definition.name)
            .put("scheduledAt", occurrenceAt)
            .put("frequency", schedule.frequency.name)
            .toString()
        val dispatches = engine.evaluate(AutomationInput(
            eventId = eventId,
            providerId = "internal.schedule",
            eventType = "internal.schedule",
            payloadJson = payload,
            receivedAtEpochMillis = occurrenceAt
        ))
        dispatches.forEach { scheduler.enqueue(it) }
        if (dispatches.isNotEmpty()) scheduleDispatchWork(applicationContext, 0L)

        // APPEND_OR_REPLACE queues the next occurrence behind this worker without
        // cancelling the currently running occurrence.
        enqueueNextOccurrence(applicationContext, definition, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
}
