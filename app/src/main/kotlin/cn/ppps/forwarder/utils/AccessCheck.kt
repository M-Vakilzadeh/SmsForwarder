package cn.ppps.forwarder.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Reads the access items the app cannot work reliably without: notification/phone/call-log/contact
 * permissions, battery-optimization exemption, Cactus keep-alive, and the two items Android cannot
 * detect (OEM autostart and restricted settings) which the person confirms in the setup dialog.
 */
object AccessCheck {

    val RUNTIME_IDS = setOf(
        AccessId.NOTIFICATIONS,
        AccessId.PHONE_STATE,
        AccessId.CALL_LOG,
        AccessId.CONTACTS,
    )

    fun missing(context: Context): List<AccessId> {
        val runtime = RUNTIME_IDS.associateWith { isRuntimeGranted(context, it) }
        return AccessRules.missing(
            runtime = runtime,
            batteryGranted = isBatteryOptimizationIgnored(context),
            cactusEnabled = SettingUtils.enableCactus,
            autostartConfirmed = SettingUtils.autostartConfirmed,
            //Restricted settings only exists on Android 13+
            restrictedConfirmed = !hasRestrictedSettingsStep() || SettingUtils.restrictedConfirmed,
        )
    }

    fun missing(
        runtime: Map<AccessId, Boolean>,
        batteryGranted: Boolean,
        cactusEnabled: Boolean,
        autostartConfirmed: Boolean,
        restrictedConfirmed: Boolean,
    ): List<AccessId> = AccessRules.missing(runtime, batteryGranted, cactusEnabled, autostartConfirmed, restrictedConfirmed)

    fun isGranted(context: Context, id: AccessId): Boolean = when (id) {
        AccessId.NOTIFICATIONS, AccessId.PHONE_STATE, AccessId.CALL_LOG, AccessId.CONTACTS ->
            isRuntimeGranted(context, id)
        AccessId.BATTERY -> isBatteryOptimizationIgnored(context)
        AccessId.CACTUS -> SettingUtils.enableCactus
        AccessId.AUTOSTART -> SettingUtils.autostartConfirmed
        AccessId.RESTRICTED -> !hasRestrictedSettingsStep() || SettingUtils.restrictedConfirmed
    }

    fun isRuntimeGranted(context: Context, id: AccessId): Boolean = when (id) {
        AccessId.NOTIFICATIONS ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                check(context, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        AccessId.PHONE_STATE -> check(context, Manifest.permission.READ_PHONE_STATE)
        AccessId.CALL_LOG -> check(context, Manifest.permission.READ_CALL_LOG)
        AccessId.CONTACTS -> check(context, Manifest.permission.READ_CONTACTS)
        else -> false
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (e: Exception) {
            Log.w("AccessCheck", "Could not read battery optimization state: ${e.message}")
            false
        }
    }

    /** True when the phone is Android 13+; only there does the "restricted settings" step exist. */
    fun hasRestrictedSettingsStep(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun check(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
