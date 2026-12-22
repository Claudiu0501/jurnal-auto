package dk.jurnalauto.tracking

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

data class PermissionStatus(
    val fineLocation: Boolean,
    val backgroundLocation: Boolean,
    val notifications: Boolean,
    val bluetooth: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val readyForAutoTracking: Boolean
        get() = fineLocation && backgroundLocation && notifications && batteryUnrestricted
}

object PermissionHelper {
    fun status(context: Context, bluetoothNeeded: Boolean): PermissionStatus {
        val fine = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val background = if (Build.VERSION.SDK_INT >= 29) {
            granted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            fine
        }
        val notifications = if (Build.VERSION.SDK_INT >= 33) {
            granted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val bluetooth = if (!bluetoothNeeded) {
            true
        } else if (Build.VERSION.SDK_INT >= 31) {
            granted(context, Manifest.permission.BLUETOOTH_CONNECT) &&
                granted(context, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            fine
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
        return PermissionStatus(fine, background, notifications, bluetooth, battery)
    }

    fun granted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
