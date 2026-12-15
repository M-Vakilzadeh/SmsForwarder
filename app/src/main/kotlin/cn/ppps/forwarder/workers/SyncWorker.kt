package cn.ppps.forwarder.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.entity.MsgInfo
import cn.ppps.forwarder.receiver.CallReceiver
import cn.ppps.forwarder.utils.AccessCheck
import cn.ppps.forwarder.utils.AccessId
import cn.ppps.forwarder.utils.CallHistory
import cn.ppps.forwarder.utils.CallSyncPlanner
import cn.ppps.forwarder.utils.EVENT_SYNC_FINISHED
import cn.ppps.forwarder.utils.LocalCallStatus
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.SendUtils
import cn.ppps.forwarder.utils.SettingUtils
import cn.ppps.forwarder.utils.sender.WebhookSyncUtils
import com.jeremyliao.liveeventbus.LiveEventBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date

/**
 * Full sync, requested every time the app is opened and by the "Sync now" button.
 *
 * 1. Reports the device as online immediately (same payload as the periodic heartbeat).
 * 2. Reads the device call log and queues every call that has no local record yet. The first sync after
 *    setup scans the whole log once, so every call already on the phone is uploaded; later syncs look back
 *    the routine window. Calls that were already successfully sent, or that are already pending/failed with
 *    retry work, are skipped, so opening the app repeatedly never creates duplicate logs or requests.
 * 3. Re-sends existing failed/in-flight logs right away instead of waiting for the 15-minute sweep.
 *
 * The server also receives an idempotency key for every call, so even an overlapping daily batch
 * cannot create duplicate records.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            if (WebhookSyncUtils.resolveWebhookSetting() == null) {
                Log.d(TAG, "No enabled webhook channel; sync failed")
                LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                return@withContext Result.failure()
            }

            //Do not claim success or queue anything when the server address is wrong or unreachable
            val heartbeat = HeartbeatReporter.report(applicationContext)
            if (!heartbeat.serverReachable()) {
                Log.w(TAG, "Sync failed: server unavailable ($heartbeat)")
                LiveEventBus.get(EVENT_SYNC_FINISHED, Boolean::class.java).post(false)
                return@withContext Result.failure()
            }

            queueNewCalls()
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

    private suspend fun queueNewCalls() {
        if (!AccessCheck.isRuntimeGranted(applicationContext, AccessId.CALL_LOG)) {
            //No access means the log could not be read: keep the one-time full upload pending for a later sync
            Log.i(TAG, "Sync: call log access not granted, calls skipped")
            return
        }
        val now = System.currentTimeMillis()
        val seeded = SettingUtils.callHistorySeeded
        val since = CallSyncPlanner.scanStart(seeded, now, FULL_SCAN_MILLIS)
        val limit = CallSyncPlanner.scanLimit(seeded, MAX_ROWS)
        val local = Core.msg.getCallMessagesSince(since).map {
            LocalCallStatus(it.msg.from, it.msg.callDateLong, CallHistory.statusOf(it.logsList.map { log -> log.forwardStatus }))
        }
        val calls = PhoneUtils.getCallInfoList(0, limit, 0, null)
        val newCalls = CallSyncPlanner.selectNewCalls(calls, local, since, enabledCallTypes())
        if (newCalls.isEmpty()) {
            Log.i(TAG, "Sync: no new calls to queue")
        } else {
            Log.i(TAG, "Sync: queueing ${newCalls.size} call(s)")
            for (call in newCalls) {
                val simInfo = when (call.simId) {
                    0 -> "SIM1_" + SettingUtils.extraSim1
                    1 -> "SIM2_" + SettingUtils.extraSim2
                    else -> ""
                }
                if (call.name.isBlank()) {
                    val contacts = PhoneUtils.getContactByNumber(call.number)
                    call.name = if (contacts.isNotEmpty()) contacts[0].name else ""
                }
                val msgInfo = MsgInfo(
                    "call",
                    call.number,
                    PhoneUtils.getCallMsg(call),
                    Date(call.dateLong),
                    simInfo,
                    call.simId,
                    call.subId,
                    call.type,
                )
                msgInfo.callDuration = call.duration
                msgInfo.callDateLong = call.dateLong
                CallReceiver.enqueueSend(applicationContext, msgInfo)
            }
        }
        if (!seeded) {
            //Queued once: from now on only the routine window is scanned
            SettingUtils.callHistorySeeded = true
            Log.i(TAG, "Sync: first run, whole call history queued")
        }
    }

    private fun resendPendingLogs() {
        val pending = Core.logs.getIdsByTimeAndStatus(RETRY_WINDOW_HOURS, listOf(CallHistory.FAILED, CallHistory.PENDING))
        Log.i(TAG, "Sync: re-sending ${pending.size} pending log(s)")
        for (log in pending) {
            try {
                SendUtils.retrySendMsg(log.id)
            } catch (e: Exception) {
                Log.w(TAG, "Could not re-send log ${log.id}: ${e.message}")
            }
        }
    }

    private fun enabledCallTypes(): Set<Int> {
        if (!SettingUtils.enablePhone) return emptySet()
        val types = mutableSetOf<Int>()
        if (SettingUtils.enableCallType1) types.add(1)
        if (SettingUtils.enableCallType2) types.add(2)
        if (SettingUtils.enableCallType3) types.add(3)
        return types
    }

    companion object {
        private const val TAG = "SyncWorker"

        //Full scan every time: local records are checked first, so this never duplicates requests
        private const val FULL_SCAN_MILLIS = 7L * 24 * 60 * 60 * 1000
        private const val RETRY_WINDOW_HOURS = 7 * 24
        private const val MAX_ROWS = 500
    }
}
