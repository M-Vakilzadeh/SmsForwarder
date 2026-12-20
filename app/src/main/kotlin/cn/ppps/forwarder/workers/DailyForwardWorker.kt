package cn.ppps.forwarder.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cn.ppps.forwarder.R
import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.entity.MsgInfo
import cn.ppps.forwarder.receiver.CallReceiver
import cn.ppps.forwarder.utils.CallHistory
import cn.ppps.forwarder.utils.CallSyncPlanner
import cn.ppps.forwarder.utils.LocalCallStatus
import cn.ppps.forwarder.utils.BATCH_INTERVAL_DAILY
import cn.ppps.forwarder.utils.FORWARD_TIMING_DAILY
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.DailyTime
import cn.ppps.forwarder.utils.SettingUtils
import com.xuexiang.xrouter.utils.TextUtils
import com.xuexiang.xutil.resource.ResUtils.getString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * 每日汇总转发（用户可选的「每天定时统一转发」模式）。
 *
 * 到点后直接读通话记录 / 短信数据库，把最近窗口内的记录逐条走正常的转发管道（SendWorker → 规则 → 通道 → T4 持久化投递）。
 * 因为直接读数据库、不依赖广播接收器，即便实时捕获整段失效，数据到点也能补出去（与 T7 通道 C 的思路一致）。
 *
 * 幂等关键：msgInfo.date 一律设为「记录真实发生时间」(通话 dateLong / 短信 date)。
 * SendWorker 用 msgInfo.date 作为 msg.time，于是重叠窗口重读同一条记录时，
 * md5([device_mark]+[from]+[receive_time]+[org_content]) 完全一致，服务端可安全去重。
 *
 * 窗口取最近 25 小时（比 24 小时多 1 小时重叠），宁可重复也不漏——重复由服务端去重兜底。
 */
class DailyForwardWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private fun payloadString(id: Int): String = cn.ppps.forwarder.utils.AppLocale.englishContext(applicationContext).getString(id)


    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            //模式随时可能被改回实时，跑之前再确认一次
            if (SettingUtils.forwardTiming != FORWARD_TIMING_DAILY) {
                Log.d(TAG, "当前非每日汇总模式，跳过")
                return@withContext Result.success()
            }

            //窗口 = 周期 + 1 小时重叠，宁可重复也不漏（重复由服务端幂等去重兜底）
            val windowMillis = (SettingUtils.batchIntervalMinutes.toLong() + OVERLAP_MINUTES) * 60_000L
            val windowStart = System.currentTimeMillis() - windowMillis

            if (SettingUtils.dailyIncludeCall) forwardCalls(windowStart)
            if (SettingUtils.dailyIncludeSms) forwardSms(windowStart)

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "每日汇总执行异常：${e.message}", e)
            Result.retry()
        }
    }

    private fun forwardCalls(windowStart: Long) {
        val callList = PhoneUtils.getCallInfoList(0, MAX_ROWS, 0, null)
        //Skip calls that already have a local record (queued in real time or by an earlier sync/batch).
        //Their logs are retried by the sweep, so re-queueing them here would duplicate the request.
        val local = Core.msg.getCallMessagesSince(windowStart).map {
            LocalCallStatus(
                it.msg.from,
                it.msg.callDateLong,
                CallHistory.statusOf(it.logsList.map { log -> log.forwardStatus }, it.msg.callSynced),
            )
        }
        val enabledTypes = mutableSetOf<Int>()
        if (SettingUtils.enablePhone) {
            if (SettingUtils.enableCallType1) enabledTypes.add(1)
            if (SettingUtils.enableCallType2) enabledTypes.add(2)
            if (SettingUtils.enableCallType3) enabledTypes.add(3)
        }
        val newCalls = CallSyncPlanner.selectNewCalls(callList, local, windowStart, enabledTypes)
        var count = 0
        for (callInfo in newCalls) {
            val simSlot = callInfo.simId
            val simInfo = when (simSlot) {
                0 -> "SIM1_" + SettingUtils.extraSim1
                1 -> "SIM2_" + SettingUtils.extraSim2
                else -> ""
            }
            if (TextUtils.isEmpty(callInfo.name)) {
                val contacts = PhoneUtils.getContactByNumber(callInfo.number)
                callInfo.name = if (contacts.isNotEmpty()) contacts[0].name else payloadString(R.string.unknown_number)
            }

            //date 用通话真实发生时间，保证幂等键稳定
            val msgInfo = MsgInfo("call", callInfo.number, PhoneUtils.getCallMsg(callInfo), Date(callInfo.dateLong), simInfo, simSlot, callInfo.subId, callInfo.type)
            msgInfo.callDuration = callInfo.duration
            msgInfo.callDateLong = callInfo.dateLong
            CallReceiver.enqueueSend(applicationContext, msgInfo)
            count++
        }
        if (callList.size >= MAX_ROWS) Log.w(TAG, "通话记录达到读取上限 $MAX_ROWS，可能有更早的记录未纳入本次汇总")
        Log.i(TAG, "每日汇总：通话 $count 条已入队")
    }

    private fun forwardSms(windowStart: Long) {
        //type=1：收件箱（已接收），与实时短信转发一致
        val smsList = PhoneUtils.getSmsInfoList(1, MAX_ROWS, 0, "")
        var count = 0
        for (smsInfo in smsList) {
            if (smsInfo.date < windowStart) continue

            val simSlot = smsInfo.simId
            val simInfo = when (simSlot) {
                0 -> "SIM1_" + SettingUtils.extraSim1
                1 -> "SIM2_" + SettingUtils.extraSim2
                else -> ""
            }
            //date 用短信真实时间，保证幂等键稳定
            val msgInfo = MsgInfo("sms", smsInfo.number, smsInfo.content, Date(smsInfo.date), simInfo, simSlot, smsInfo.subId)
            CallReceiver.enqueueSend(applicationContext, msgInfo)
            count++
        }
        if (smsList.size >= MAX_ROWS) Log.w(TAG, "短信达到读取上限 $MAX_ROWS，可能有更早的短信未纳入本次汇总")
        Log.i(TAG, "每日汇总：短信 $count 条已入队")
    }

    companion object {
        private const val TAG = "DailyForwardWorker"
        private const val UNIQUE = "daily_forward_digest"

        //读取窗口在周期基础上多留 1 小时重叠，宁可重复也不漏（重复由服务端幂等去重兜底）
        private const val OVERLAP_MINUTES = 60L

        //WorkManager 周期下限即 15 分钟
        private const val MIN_PERIOD_MINUTES = 15L

        //单次读取上限，避免极端情况一次拉爆内存
        private const val MAX_ROWS = 500

        /**
         * 按当前设置（重新）安排定时汇总任务。
         * - 非每日模式：取消任务；
         * - 每天定时(间隔>=1440)：以「距下一个设定时间点」为初始延迟，安排 24 小时周期任务；
         * - 每 N 分钟：安排 N 分钟周期任务（下限 15 分钟）。
         *
         * reanchor=false (used at app start): keep an existing job (KEEP). If a daily job missed its slot because of
         * no network or Doze, re-enqueueing would push it to tomorrow and skip that day. Settings changes and
         * config imports use the default true to re-anchor to the new settings immediately.
         */
        fun schedule(context: Context, reanchor: Boolean = true) {
            val wm = WorkManager.getInstance(context)
            if (SettingUtils.forwardTiming != FORWARD_TIMING_DAILY) {
                wm.cancelUniqueWork(UNIQUE)
                Log.d(TAG, "非定时汇总模式，已取消任务")
                return
            }
            val interval = SettingUtils.batchIntervalMinutes
            val request = if (interval >= BATCH_INTERVAL_DAILY) {
                //每天定时：24 小时周期 + 初始延迟到下一个设定时间点
                PeriodicWorkRequestBuilder<DailyForwardWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(DailyTime.delayUntilSlot(SettingUtils.dailyForwardTime), TimeUnit.MILLISECONDS)
                    .build()
            } else {
                //每 N 分钟
                val period = interval.toLong().coerceAtLeast(MIN_PERIOD_MINUTES)
                PeriodicWorkRequestBuilder<DailyForwardWorker>(period, TimeUnit.MINUTES).build()
            }
            //CANCEL_AND_REENQUEUE（即旧 REPLACE 的非废弃写法）：变更间隔/时间后立即按新排程重来
            val policy = if (reanchor) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
            wm.enqueueUniquePeriodicWork(UNIQUE, policy, request)
            Log.d(TAG, "已安排定时汇总任务，interval=${interval}min")
        }

    }
}
