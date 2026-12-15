package cn.ppps.forwarder.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import cn.ppps.forwarder.R

/**
 * Two separate channels so the default always-on notification is silent and never vibrates.
 * Enabling vibration switches to the vibrate channel (requires an app/service restart to apply).
 */
object ForegroundNotificationChannel {

    const val SILENT_ID = "cn.ppps.forwarder.silent"
    const val VIBRATE_ID = "cn.ppps.forwarder.vibrate"

    fun id(): String = if (SettingUtils.enableNotificationVibration) VIBRATE_ID else SILENT_ID

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ui = AppLocale.localizedContext(context)

            val silent = NotificationChannel(
                SILENT_ID,
                ui.getString(R.string.foreground_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            silent.description = ui.getString(R.string.notification_content)
            silent.setSound(null, null)
            silent.enableVibration(false)
            silent.enableLights(false)
            nm.createNotificationChannel(silent)

            val vibrate = NotificationChannel(
                VIBRATE_ID,
                ui.getString(R.string.foreground_service_channel_name_vibrate),
                NotificationManager.IMPORTANCE_HIGH
            )
            vibrate.description = ui.getString(R.string.notification_content)
            vibrate.enableVibration(true)
            vibrate.vibrationPattern = longArrayOf(0, 1000, 500, 1000)
            vibrate.enableLights(true)
            vibrate.lightColor = Color.GREEN
            nm.createNotificationChannel(vibrate)
        } catch (e: Exception) {
            Log.w("ForegroundNotificationChannel", "Creating channels failed: ${e.message}")
        }
    }
}
