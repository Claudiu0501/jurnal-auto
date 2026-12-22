package dk.jurnalauto.regnskab

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class RegnskabSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        val result = RegnskabSyncCoordinator.syncNow(applicationContext, manual = manual)
        return when {
            result.success -> Result.success()
            result.message.contains("Lipsește") || result.message.contains("oprită") -> Result.success()
            else -> Result.retry()
        }
    }

    companion object {
        const val KEY_MANUAL = "manual"
    }
}
