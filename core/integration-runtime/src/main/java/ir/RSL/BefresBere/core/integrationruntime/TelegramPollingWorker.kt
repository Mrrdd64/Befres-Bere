package ir.RSL.BefresBere.core.integrationruntime

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.RSL.BefresBere.core.integrationapi.IntegrationClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Best-effort phone-side Telegram and IMAP polling. Android may defer periodic work,
 * so this worker is not a real-time delivery guarantee.
 */
class TelegramPollingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val client: IntegrationClient = IntegrationRuntime.get(applicationContext)
        val active = client.connections().filter {
            it.enabled && it.providerId in setOf("telegram.bot", "bale.bot", "email.smtp", "website.rest")
        }
        var failed = false
        active.forEach { connection ->
            val result = client.pollIncomingEvents(connection.id)
            if (!result.success) failed = true
        }
        if (failed) Result.retry() else Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "befres-bere-integration-polling"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TelegramPollingWorker>(
                15, TimeUnit.MINUTES
            ).setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            ).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
