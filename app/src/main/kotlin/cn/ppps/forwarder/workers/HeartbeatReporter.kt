package cn.ppps.forwarder.workers

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.utils.AppUtils
import cn.ppps.forwarder.utils.EVENT_ONLINE_UPDATED
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.sender.WebhookResult
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import com.google.gson.Gson
import com.jeremyliao.liveeventbus.LiveEventBus
import com.xuexiang.xutil.net.NetworkUtils

enum class HeartbeatOutcome { SUCCESS, RETRY, GAVE_UP }

/** A full sync only counts as successful when the server actually accepted the online report. */
fun HeartbeatOutcome.serverReachable(): Boolean = this == HeartbeatOutcome.SUCCESS

/**
 * Sends the device status ("online") report.
 *
 * Extracted from [HeartbeatWorker] so that opening the app can report immediately, not only on the
 * 30-minute schedule. A successful report updates [SettingUtils.lastOnlineTime], which the simple
 * screen shows as "last online".
 */
object HeartbeatReporter {

    private const val TAG = "HeartbeatReporter"

    fun report(context: Context): HeartbeatOutcome {
        return try {
            val setting = WebhookSyncUtils.resolveWebhookSetting()
            if (setting == null) {
                Log.d(TAG, "No enabled webhook channel; skipping heartbeat")
                return HeartbeatOutcome.GAVE_UP
            }
            val url = WebhookSyncUtils.heartbeatUrl(setting, SettingUtils.netAlertUrl)
            when (val result = WebhookSyncUtils.postJson(setting, url, Gson().toJson(buildPayload(context)))) {
                is WebhookResult.Success -> {
                    val now = System.currentTimeMillis()
                    SettingUtils.lastOnlineTime = now
                    LiveEventBus.get(EVENT_ONLINE_UPDATED, Long::class.java).post(now)
                    HeartbeatOutcome.SUCCESS
                }
                is WebhookResult.RetryableFailure -> {
                    Log.w(TAG, "Heartbeat retryable failure: ${result.reason}")
                    HeartbeatOutcome.RETRY
                }
                is WebhookResult.PermanentFailure -> {
                    //A 4xx will not succeed on retry; wait for the next cycle
                    Log.e(TAG, "Heartbeat permanently rejected: ${result.reason}")
                    HeartbeatOutcome.GAVE_UP
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Heartbeat failed: ${e.message}", e)
            HeartbeatOutcome.RETRY
        }
    }

    private fun buildPayload(context: Context): Map<String, Any> {
        var batteryPct = -1
        var charging = false
        try {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryIntent != null) {
                val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) batteryPct = level * 100 / scale
                val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read battery state: ${e.message}")
        }

        val networkType = try {
            NetworkUtils.getNetStateType().name.removePrefix("NET_")
        } catch (e: Exception) {
            "UNKNOWN"
        }

        val pendingLogs = try {
            Core.logs.getIdsByTimeAndStatus(0, listOf(0, 1)).size
        } catch (e: Exception) {
            -1
        }

        val ignoreBatteryOptimization = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                powerManager.isIgnoringBatteryOptimizations(context.packageName)
            } catch (e: Exception) {
                false
            }
        } else {
            true
        }

        return mapOf(
            "device_mark" to SettingUtils.extraDeviceMark,
            "expert_phone" to SettingUtils.expertPhone,
            "app_version" to AppUtils.getAppVersionName(),
            "android_version" to Build.VERSION.RELEASE,
            "android_sdk" to Build.VERSION.SDK_INT,
            "oem" to (Build.MANUFACTURER + " " + Build.MODEL),
            "battery_pct" to batteryPct,
            "charging" to charging,
            "connected" to true,
            "network_type" to networkType,
            "pending_logs" to pendingLogs,
            "last_success_time" to SettingUtils.lastForwardSuccessTime,
            "last_sync_time" to SettingUtils.lastSyncTime,
            "perm_read_call_log" to hasPermission(context, "android.permission.READ_CALL_LOG"),
            "perm_read_phone_state" to hasPermission(context, "android.permission.READ_PHONE_STATE"),
            "ignore_battery_optimization" to ignoreBatteryOptimization,
            "timestamp" to System.currentTimeMillis()
        )
    }

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
