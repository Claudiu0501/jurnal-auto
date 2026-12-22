package dk.jurnalauto.backup

import android.content.Context
import dk.jurnalauto.JurnalAutoApp
import dk.jurnalauto.domain.BackupJson
import dk.jurnalauto.regnskab.RegnskabSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

object BackupCoordinator {
    suspend fun backupToPc(context: Context): PcBackupResult = withContext(Dispatchers.IO) {
        val app = context.applicationContext as JurnalAutoApp
        val settings = app.container.settingsStore.settings.first()
        val client = PcBackupClient(app)
        val targets = client.resolveTargets(settings.manualPcAddresses)
        if (targets.isEmpty()) {
            val message = "Niciun PC JurnalAuto nu a răspuns pe Wi-Fi."
            app.container.backupRepository.recordBackupFailure(message)
            return@withContext PcBackupResult(false, message = message)
        }
        val payload = app.container.backupRepository.createPostPayload()
        val key = settings.backupKey.ifBlank { "jurnalauto-backup" }
        var lastFailure = PcBackupResult(false, message = "Niciun PC JurnalAuto nu a răspuns pe Wi-Fi.")
        targets.forEach { target ->
            val result = client.postBackup(target, key, payload)
            if (result.success) {
                app.container.backupRepository.recordBackupSuccess(result.pcName.ifBlank { target.host })
                return@withContext result
            }
            lastFailure = result
        }
        app.container.backupRepository.recordBackupFailure(lastFailure.message)
        lastFailure
    }

    suspend fun exportJson(context: Context): String {
        val app = context.applicationContext as JurnalAutoApp
        return app.container.backupRepository.createBackupJson()
    }

    suspend fun restoreJson(context: Context, json: String) {
        val app = context.applicationContext as JurnalAutoApp
        // Validate before replacing local data.
        BackupJson.decode(json)
        app.container.backupRepository.restoreFromJson(json)
        val settings = app.container.settingsStore.settings.first()
        BackupScheduler.sync(app, settings.wifiBackupEnabled)
        RegnskabSyncScheduler.syncPeriodic(app, settings.regnskabAutoSync && settings.regnskabToken.isNotBlank())
        RegnskabSyncScheduler.requestNow(app)
    }
}
