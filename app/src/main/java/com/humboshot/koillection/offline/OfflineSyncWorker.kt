package com.humboshot.koillection.offline

import android.app.KeyguardManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.humboshot.koillection.auth.AuthStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Runs one offline sync, started by the user or by the daily schedule. */
class OfflineSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val scheduled = inputData.getBoolean(KEY_SCHEDULED, false)

        // The saved login can only be read while the device is unlocked. Try again later.
        val keyguard = applicationContext.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceLocked == true) return Result.retry()

        val loggedIn = withContext(Dispatchers.IO) {
            AuthStore.load()
            AuthStore.isLoggedIn.value == true
        }
        if (!loggedIn) {
            OfflineSync.markIdle()
            return Result.success()
        }

        OfflineSettings.load()
        return OfflineSync.run(OfflineSettings.mode.value).fold(
            onSuccess = { Result.success() },
            // Only the daily sync tries again by itself. The user sees the error of "Sync now" and can tap again.
            onFailure = { if (scheduled && it.isNetworkError()) Result.retry() else Result.failure() },
        )
    }

    companion object {
        internal const val KEY_SCHEDULED = "scheduled"
    }
}

object OfflineSyncScheduler {
    private const val WORK_NOW = "offline_sync_now"
    private const val WORK_DAILY = "offline_sync_daily"

    fun syncNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NOW, ExistingWorkPolicy.KEEP, request)
        OfflineSync.markWaiting()
    }

    fun cancelSyncNow(context: Context) {
        OfflineSync.markStoppedByUser()
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NOW)
    }

    /** Once a day on Wi-Fi or another unmetered network, when the battery is not low. */
    fun setDailySync(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_DAILY)
            return
        }
        val request = PeriodicWorkRequestBuilder<OfflineSyncWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setInputData(workDataOf(OfflineSyncWorker.KEY_SCHEDULED to true))
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_DAILY, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelAll(context: Context) {
        OfflineSync.markStoppedByUser()
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(WORK_NOW)
        workManager.cancelUniqueWork(WORK_DAILY)
    }
}
