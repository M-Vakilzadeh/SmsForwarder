package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo

/** Local delivery state of one call, taken from the app's own forwarding log. */
data class LocalCallStatus(val number: String, val date: Long, val status: Int)

/** [serverVerified] is null when the server was not checked for this range, true when found there, false when missing. */
data class SimpleCall(val info: CallInfo, val status: Int, val serverVerified: Boolean? = null)

/**
 * Merges the device call log with the local forwarding log for the simple screen.
 *
 * The device call log is the source of truth for "which calls exist"; the local log only adds the
 * delivery state. Calls captured before the app was installed therefore still show up, marked as
 * not sent. Newest calls come first.
 */
object CallHistory {

    const val NO_RECORD = -1
    const val FAILED = 0
    const val PENDING = 1
    const val SENT = 2

    fun mergeStatus(first: Int, second: Int): Int {
        if (first == SENT || second == SENT) return SENT
        if (first == PENDING || second == PENDING) return PENDING
        if (first == FAILED || second == FAILED) return FAILED
        return NO_RECORD
    }

    /** Best result of all delivery attempts; a batch-synced call counts as sent without local logs. */
    fun statusOf(logStatuses: List<Int>, callSynced: Boolean = false): Int {
        if (callSynced) return SENT
        var status = NO_RECORD
        for (logStatus in logStatuses) status = mergeStatus(status, logStatus)
        return if (status == NO_RECORD) FAILED else status
    }

    fun merge(
        calls: List<CallInfo>,
        local: List<LocalCallStatus>,
        dateKey: Int? = null,
        serverVerification: Map<String, Boolean>? = null,
        completeMonths: Set<Int>? = null,
    ): List<SimpleCall> {
        val statusByCall = HashMap<String, Int>()
        for (entry in local) {
            val key = CallSyncPlanner.key(entry.number, entry.date)
            statusByCall[key] = mergeStatus(statusByCall[key] ?: NO_RECORD, entry.status)
        }
        val occurrences = HashMap<String, Int>()
        return calls
            .asSequence()
            .filter { it.dateLong > 0L && it.type in 1..3 }
            .map { call ->
                val baseKey = CallSyncPlanner.key(call.number, call.dateLong)
                val occurrence = occurrences[baseKey] ?: 0
                occurrences[baseKey] = occurrence + 1
                val month = SaleCallSync.monthOf(JalaliDate.key(call.dateLong))
                val verified = serverVerification?.get(baseKey + "#" + occurrence)
                    ?: if (completeMonths?.contains(month) == true) true else null
                SimpleCall(call, statusByCall[baseKey] ?: NO_RECORD, verified)
            }
            .filter { dateKey == null || JalaliDate.key(it.info.dateLong) == dateKey }
            .sortedByDescending { it.info.dateLong }
            .toList()
    }
}
