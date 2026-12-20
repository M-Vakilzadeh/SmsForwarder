package cn.ppps.forwarder.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.utils.AccessCheck
import cn.ppps.forwarder.utils.AccessId
import cn.ppps.forwarder.utils.CallHistory
import cn.ppps.forwarder.utils.EVENT_SYNC_FINISHED
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.SaleCallBatchSync
import cn.ppps.forwarder.utils.SendUtils
import cn.ppps.forwarder.utils.ServerSetup
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import com.jeremyliao.liveeventbus.LiveEventBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full sync, requested every time the app is opened and by the "Sync now" button.
 *
 * 1. Reports the device as online immediately (same payload as the periodic heartbeat).
 * 2. Checks all local ended calls month by month against sale_call_logs (one read per changed or
 *    incomplete Jalali month) and sends only missing calls in batches of 200 through the batch API.
 * 3. Re-sends pending/failed non-call logs (SMS/app) right away instead of waiting for the sweep.
 *    Call logs are handled by the monthly batch sync above, never by per-call historical requests.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val setting = WebhookSyncUtils.resolveWebhookSetting()
            if (setting == null) {
                Log.d(TAG, "No enabled webhook channel; sync failed")
                LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                return@withContext Result.failure()
            }

            //Do not claim success when the server address is wrong or unreachable
            val heartbeat = HeartbeatReporter.report(applicationContext)
            if (!heartbeat.serverReachable()) {
                Log.w(TAG, "Sync failed: server unavailable ($heartbeat)")
                LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                return@withContext Result.failure()
            }

            if (AccessCheck.isRuntimeGranted(applicationContext, AccessId.CALL_LOG)) {
                val user = SettingUtils.extraDeviceMark.trim()
                val expertPhone = SettingUtils.expertPhone.trim()
                val apiKey = SettingUtils.saleCallLogsApiKey.trim()
                if (user.isEmpty() || ServerSetup.validPhone(expertPhone) == null) {
                    Log.w(TAG, "Call-log sync failed: Persian name or phone number is not configured")
                    LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                    return@withContext Result.failure()
                }
                when (val outcome = SaleCallBatchSync.sync(setting, apiKey, user, expertPhone)) {
                    is SaleCallBatchSync.Outcome.Failure -> {
                        Log.w(TAG, "Call-log sync failed: ${outcome.reason}")
                        LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                        return@withContext Result.failure()
                    }
                    is SaleCallBatchSync.Outcome.Success -> {
                        Log.i(TAG, "Call-log sync completed; sent ${outcome.sent} call(s)")
                    }
                }
            } else {
                Log.i(TAG, "Sync: call log access not granted, call-log sync skipped")
            }

            resendPendingLogs()

            SettingUtils.lastSyncTime = System.currentTimeMillis()
            LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(true)
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed: ${e.message}", e)
            LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
            Result.failure()
        }
    }

    private fun resendPendingLogs() {
        val pending = Core.logs.getIdsByTimeAndStatus(RETRY_WINDOW_HOURS, listOf(CallHistory.FAILED, CallHistory.PENDING))
            .filter { it.type != "call" }
        Log.i(TAG, "Sync: re-sending ${pending.size} pending non-call log(s)")
        for (log in pending) {
            try {
                SendUtils.retrySendMsg(log.id)
            } catch (e: Exception) {
                Log.w(TAG, "Could not re-send log ${log.id}: ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val RETRY_WINDOW_HOURS = 7 * 24
    }
}
