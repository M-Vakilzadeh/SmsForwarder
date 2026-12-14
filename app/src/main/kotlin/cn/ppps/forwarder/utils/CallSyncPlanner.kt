package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo

/**
 * Decides which device calls still need to be queued.
 *
 * Any local record (sent, pending or failed) counts as "known": pending/failed records are handled
 * by the retry sweep, so queueing the same call again would create a duplicate log and a duplicate
 * request to the server.
 */
object CallSyncPlanner {

    fun key(number: String, date: Long): String = number.trim() + "|" + date

    fun selectNewCalls(
        calls: List<CallInfo>,
        local: List<LocalCallStatus>,
        since: Long,
        enabledTypes: Set<Int>,
    ): List<CallInfo> {
        val known = local.mapTo(HashSet()) { key(it.number, it.date) }
        return calls.filter { call ->
            call.dateLong > 0L &&
                    call.dateLong >= since &&
                    call.type in enabledTypes &&
                    key(call.number, call.dateLong) !in known
        }
    }
}
