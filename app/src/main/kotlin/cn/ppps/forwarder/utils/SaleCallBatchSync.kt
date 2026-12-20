package cn.ppps.forwarder.utils

import cn.ppps.forwarder.core.Core
import cn.ppps.forwarder.database.entity.Msg
import cn.ppps.forwarder.entity.CallInfo
import cn.ppps.forwarder.entity.setting.WebhookSetting
import com.jeremyliao.liveeventbus.LiveEventBus
import kotlinx.coroutines.delay
import java.util.Date

/** In-process progress of the running call-log batch sync, observed by the simple screen. */
object SaleCallSyncProgressStore {

    @Volatile
    var progress: SaleCallSyncProgress = SaleCallSyncProgress()

    fun update(value: SaleCallSyncProgress) {
        progress = value
        LiveEventBus.get(EVENT_CALL_SYNC_PROGRESS, Long::class.java).post(System.currentTimeMillis())
    }
}

/**
 * Principled full call-log sync:
 *
 * 1. Group every local ended call by Jalali month.
 * 2. For each changed/incomplete month, fetch the server rows once and compute missing calls.
 *    Complete months with the same local signature are skipped (no redundant server calls).
 * 3. Send all missing calls in batches of 200 via the batch write API, updating local records and
 *    per-month status after each accepted batch.
 */
object SaleCallBatchSync {

    sealed class Outcome {
        data class Success(val sent: Int) : Outcome()
        data class Failure(val reason: String, val retryable: Boolean) : Outcome()
    }

    private const val MAX_BATCH_ATTEMPTS = 2
    private const val RETRY_DELAY_MS = 1500L

    suspend fun sync(
        setting: WebhookSetting,
        apiKey: String,
        user: String,
        expertPhone: String = "",
    ): Outcome {
        val allCalls = PhoneUtils.getCallInfoList(0, Int.MAX_VALUE, 0, null)
            .filter { it.dateLong > 0L && it.type in 1..3 }
        val groups = allCalls
            .groupBy { SaleCallSync.monthOf(JalaliDate.key(it.dateLong)) }
            .toSortedMap(compareByDescending { it })

        val stored = SaleCallMonths.parse(SettingUtils.callSyncMonthStatus).toMutableMap()
        stored.keys.retainAll(groups.keys)
        persist(stored)

        val totalMonths = groups.size
        var monthIndex = 0
        val missingByMonth = LinkedHashMap<Int, MutableList<CallInfo>>()

        for ((month, calls) in groups) {
            monthIndex++
            val signature = SaleCallSync.monthSignature(calls)
            val previous = stored[month]
            if (!SaleCallMonths.needsCheck(previous, signature)) continue

            SaleCallSyncProgressStore.update(
                SaleCallSyncProgress(
                    phase = SaleCallSync.PHASE_CHECKING,
                    currentMonth = month,
                    monthIndex = monthIndex,
                    monthsTotal = totalMonths,
                )
            )
            val (fromPdate, toPdate) = SaleCallSync.monthRange(month)
            when (val result = SaleCallLogsApi.fetchRange(setting, apiKey, user, fromPdate, toPdate)) {
                is SaleCallLogsApi.FetchResult.Failure -> {
                    stored[month] = MonthSyncRecord(
                        month = month,
                        localCount = calls.size,
                        missingCount = calls.size,
                        status = SaleCallMonths.STATUS_FAILED,
                        signature = signature,
                        checkedAt = System.currentTimeMillis(),
                    )
                    persist(stored)
                    SaleCallSyncProgressStore.update(
                        SaleCallSyncProgress(
                            phase = SaleCallSync.PHASE_FAILED,
                            currentMonth = month,
                            monthIndex = monthIndex,
                            monthsTotal = totalMonths,
                        )
                    )
                    return Outcome.Failure(result.reason, result.retryable)
                }
                is SaleCallLogsApi.FetchResult.Success -> {
                    val present = SaleCallSync.findPresentCalls(calls, result.rows)
                    markExistingSynced(present)
                    val missing = SaleCallSync.findMissingCalls(calls, result.rows)
                    val status = if (missing.isEmpty()) SaleCallMonths.STATUS_COMPLETE else SaleCallMonths.STATUS_INCOMPLETE
                    stored[month] = MonthSyncRecord(
                        month = month,
                        localCount = calls.size,
                        missingCount = missing.size,
                        status = status,
                        signature = signature,
                        checkedAt = System.currentTimeMillis(),
                    )
                    persist(stored)
                    if (missing.isNotEmpty()) missingByMonth[month] = missing.toMutableList()
                    SaleCallSyncProgressStore.update(
                        SaleCallSyncProgress(
                            phase = SaleCallSync.PHASE_CHECKING,
                            currentMonth = month,
                            monthIndex = monthIndex,
                            monthsTotal = totalMonths,
                        )
                    )
                }
            }
        }

        persist(stored)
        val allMissing = missingByMonth.values.flatten().sortedBy { it.dateLong }
        if (allMissing.isEmpty()) {
            SettingUtils.callSyncLastCheckTime = System.currentTimeMillis()
            SaleCallSyncProgressStore.update(
                SaleCallSyncProgress(phase = SaleCallSync.PHASE_DONE, monthsTotal = totalMonths)
            )
            return Outcome.Success(0)
        }

        val batches = allMissing.chunked(SaleCallSync.BATCH_SIZE)
        var sent = 0
        for ((batchIdx, batch) in batches.withIndex()) {
            SaleCallSyncProgressStore.update(
                SaleCallSyncProgress(
                    phase = SaleCallSync.PHASE_SENDING,
                    batchIndex = batchIdx + 1,
                    batchTotal = batches.size,
                    batchSize = batch.size,
                    sentCalls = sent,
                    totalMissing = allMissing.size,
                    monthsTotal = totalMonths,
                )
            )
            val rows = batch.map { SaleCallSync.toBatchRow(it) }
            var failure: SaleCallLogsApi.BatchResult.Failure? = null
            var accepted = false
            var attempt = 0
            while (attempt < MAX_BATCH_ATTEMPTS && !accepted) {
                when (val result = SaleCallLogsApi.postBatch(setting, apiKey, user, rows, expertPhone)) {
                    is SaleCallLogsApi.BatchResult.Success -> {
                        if (result.outcome.received != rows.size) {
                            failure = SaleCallLogsApi.BatchResult.Failure(
                                "Server accepted ${result.outcome.received}/${rows.size}", false
                            )
                        } else {
                            accepted = true
                        }
                    }
                    is SaleCallLogsApi.BatchResult.Failure -> {
                        failure = result
                        if (result.retryable && attempt + 1 < MAX_BATCH_ATTEMPTS) {
                            attempt++
                            delay(RETRY_DELAY_MS * attempt)
                        } else {
                            break
                        }
                    }
                }
            }
            if (!accepted) {
                SaleCallSyncProgressStore.update(
                    SaleCallSyncProgress(
                        phase = SaleCallSync.PHASE_FAILED,
                        batchIndex = batchIdx + 1,
                        batchTotal = batches.size,
                        batchSize = batch.size,
                        sentCalls = sent,
                        totalMissing = allMissing.size,
                        monthsTotal = totalMonths,
                    )
                )
                return Outcome.Failure(failure?.reason ?: "Batch failed", failure?.retryable ?: false)
            }

            markLocalSynced(batch)
            sent += batch.size
            val batchByMonth = batch.groupBy { SaleCallSync.monthOf(JalaliDate.key(it.dateLong)) }
            for ((month, monthCalls) in batchByMonth) {
                val record = stored[month] ?: continue
                val left = (record.missingCount - monthCalls.size).coerceAtLeast(0)
                stored[month] = record.copy(
                    missingCount = left,
                    status = if (left == 0) SaleCallMonths.STATUS_COMPLETE else SaleCallMonths.STATUS_INCOMPLETE,
                    checkedAt = System.currentTimeMillis(),
                )
            }
            persist(stored)
            SaleCallSyncProgressStore.update(
                SaleCallSyncProgress(
                    phase = SaleCallSync.PHASE_SENDING,
                    batchIndex = batchIdx + 1,
                    batchTotal = batches.size,
                    batchSize = batch.size,
                    sentCalls = sent,
                    totalMissing = allMissing.size,
                    monthsTotal = totalMonths,
                )
            )
        }

        SettingUtils.callSyncLastCheckTime = System.currentTimeMillis()
        SaleCallSyncProgressStore.update(
            SaleCallSyncProgress(
                phase = SaleCallSync.PHASE_DONE,
                batchTotal = batches.size,
                sentCalls = sent,
                totalMissing = allMissing.size,
                monthsTotal = totalMonths,
            )
        )
        return Outcome.Success(sent)
    }

    private fun persist(records: Map<Int, MonthSyncRecord>) {
        SettingUtils.callSyncMonthStatus = SaleCallMonths.encode(records)
    }

    //Calls already confirmed on the server keep their existing local rows, now marked synced
    private suspend fun markExistingSynced(calls: List<CallInfo>) {
        for (call in calls) {
            Core.msg.markCallSynced(call.number, call.dateLong)
        }
    }

    private suspend fun markLocalSynced(calls: List<CallInfo>) {
        for (call in calls) {
            val simInfo = when (call.simId) {
                0 -> "SIM1_" + SettingUtils.extraSim1
                1 -> "SIM2_" + SettingUtils.extraSim2
                else -> ""
            }
            val msg = Msg(
                id = 0,
                type = "call",
                from = call.number,
                content = PhoneUtils.getCallMsg(call),
                simSlot = call.simId,
                simInfo = simInfo,
                subId = call.subId,
                callType = call.type,
                time = Date(call.dateLong),
            ).also {
                it.callDuration = call.duration
                it.callDateLong = call.dateLong
                it.callSynced = true
            }
            Core.msg.insertCallOnce(msg)
            Core.msg.markCallSynced(call.number, call.dateLong)
            Core.logs.markCallLogsSent(call.number, call.dateLong, "batch sync")
        }
    }
}
