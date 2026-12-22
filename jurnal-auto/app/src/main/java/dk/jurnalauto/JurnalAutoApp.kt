package dk.jurnalauto

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dk.jurnalauto.backup.BackupRepository
import dk.jurnalauto.backup.BackupScheduler
import dk.jurnalauto.data.db.AppDatabase
import dk.jurnalauto.data.prefs.SettingsStore
import dk.jurnalauto.data.repo.PlaceRepository
import dk.jurnalauto.data.repo.TripRepository
import dk.jurnalauto.geo.AddressResolver
import dk.jurnalauto.regnskab.RegnskabSyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class JurnalAutoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().userAgentValue = packageName
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        container = AppContainer(this)
        createNotificationChannel()
        CoroutineScope(Dispatchers.IO).launch {
            val settings = container.settingsStore.settings.first()
            BackupScheduler.sync(this@JurnalAutoApp, settings.wifiBackupEnabled)
            RegnskabSyncScheduler.syncPeriodic(
                this@JurnalAutoApp,
                settings.regnskabAutoSync && settings.regnskabToken.isNotBlank(),
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TRACKING_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val TRACKING_CHANNEL_ID = "tracking"
    }
}

class AppContainer(app: Application) {
    val database = AppDatabase.create(app)
    val settingsStore = SettingsStore(app)
    val tripRepository = TripRepository(
        tripDao = database.tripDao(),
        routePointDao = database.routePointDao(),
        placeDao = database.placeDao(),
        pendingDeletes = { settingsStore.pendingDeletes.first() },
        savePendingDeletes = { settingsStore.setPendingDeletes(it) },
        onTripsChanged = {
            RegnskabSyncScheduler.requestNow(app)
        },
    )
    val placeRepository = PlaceRepository(database.placeDao())
    val addressResolver = AddressResolver(app)
    val backupRepository = BackupRepository(app, database, settingsStore)
}
