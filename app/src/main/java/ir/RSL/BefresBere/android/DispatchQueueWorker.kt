package ir.RSL.BefresBere.android
import android.content.Context
import androidx.work.*
import ir.RSL.BefresBere.core.integrationapi.IntegrationAction
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import ir.RSL.BefresBere.feature.ajan.PersistentOperationMonitor
import ir.RSL.BefresBere.feature.chaparkhane.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import org.json.JSONObject

internal fun scheduleDispatchWork(context: Context, delayMillis: Long) {
    val request = OneTimeWorkRequestBuilder<DispatchQueueWorker>()
        .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork("chaparkhane_dispatch_queue", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
}
class DispatchQueueWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            val client = IntegrationRuntime.get(applicationContext)
            val monitor = PersistentOperationMonitor(applicationContext)
            val scheduler = PersistentDispatchScheduler(applicationContext, monitor, DispatchExecutor { request ->
                val result = client.execute(IntegrationAction(request.connectionId, request.method, request.body))
                DispatchExecutionResult(result.success, JSONObject().put("statusCode", result.statusCode ?: JSONObject.NULL).toString(), result.error)
            })
            scheduler.runDue()
            val next = scheduler.pending().minOfOrNull { it.scheduledAtEpochMillis }
            if (next != null) scheduleDispatchWork(applicationContext, (next - System.currentTimeMillis()).coerceAtLeast(0L))
        }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
    }
}
