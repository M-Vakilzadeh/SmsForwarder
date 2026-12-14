package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo

/** Local delivery state of one call, taken from the app's own forwarding log. */
data class LocalCallStatus(val number: String, val date: Long, val status: Int)

data class SimpleCall(val info: CallInfo, val status: Int)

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

    /** Worst-to-best result of all delivery attempts of one call. */
    fun statusOf(logStatuses: List<Int>): Int {
        var status = NO_RECORD
        for (logStatus in logStatuses) status = mergeStatus(status, logStatus)
        return if (status == NO_RECORD) FAILED else status
    }

    fun merge(calls: List<CallInfo>, local: List<LocalCallStatus>, dateKey: Int? = null): List<SimpleCall> {
        val statusByCall = HashMap<String, Int>()
        for (entry in local) {
            val key = CallSyncPlanner.key(entry.number, entry.date)
            statusByCall[key] = mergeStatus(statusByCall[key] ?: NO_RECORD, entry.status)
        }
        return calls
            .asSequence()
            .filter { it.dateLong > 0L && it.type in 1..3 }
            .map { SimpleCall(it, statusByCall[CallSyncPlanner.key(it.number, it.dateLong)] ?: NO_RECORD) }
            .filter { dateKey == null || JalaliDate.key(it.info.dateLong) == dateKey }
            .sortedByDescending { it.info.dateLong }
            .toList()
    }
}
