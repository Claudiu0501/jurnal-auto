package dk.jurnalauto.tracking

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

object TrackingController {
    fun startAuto(context: Context) {
        val intent = Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_START_AUTO)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopAuto(context: Context) {
        context.startService(Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_STOP_AUTO))
    }

    fun startManual(context: Context) {
        val intent = Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_MANUAL_START)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopManual(context: Context) {
        context.startService(Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_MANUAL_STOP))
    }
}
