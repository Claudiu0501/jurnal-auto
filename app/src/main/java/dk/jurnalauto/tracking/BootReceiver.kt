package dk.jurnalauto.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dk.jurnalauto.JurnalAutoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext as JurnalAutoApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.settingsStore.settings.first()
                if (settings.autoTrackingEnabled) {
                    TrackingController.startAuto(context.applicationContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
