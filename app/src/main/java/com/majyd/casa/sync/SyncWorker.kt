package com.majyd.casa.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException

/** Periodic client-side fallback; the foreground coordinator remains responsible for fast sync. */
class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                SyncAppEntryPoint::class.java,
            )
            // No peer or a disallowed network is a valid periodic-sync outcome.
            // The next periodic run will try again; it must not appear as a failed worker.
            entryPoint.syncCoordinator().synchronizeAutomatically()
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Periodic synchronization failed", error)
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "CasaSyncWorker"
    }
}
