package dk.jurnalauto.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class BackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        BackupCoordinator.backupToPc(applicationContext)
        // The next daily window retries if the PC was offline; tight WorkManager retries waste battery.
        return Result.success()
    }
}
