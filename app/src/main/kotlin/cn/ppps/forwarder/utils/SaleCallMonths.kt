package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import com.google.gson.Gson

/** Persisted sync state of one Jalali month for the current device user. */
data class MonthSyncRecord(
    val month: Int = 0,
    val localCount: Int = 0,
    val missingCount: Int = 0,
    val status: String = SaleCallMonths.STATUS_INCOMPLETE,
    val signature: String = "",
    val checkedAt: Long = 0L,
)

/** Stored as JSON in SharedPreferences so the month chips survive app restarts. */
object SaleCallMonths {

    const val STATUS_COMPLETE = "complete"
    const val STATUS_INCOMPLETE = "incomplete"
    const val STATUS_FAILED = "failed"

    private data class State(val months: List<MonthSyncRecord> = emptyList())

    fun parse(json: String): Map<Int, MonthSyncRecord> {
        if (json.isBlank()) return emptyMap()
        return try {
            val state = Gson().fromJson(json, State::class.java) ?: return emptyMap()
            state.months.orEmpty().associateBy { it.month }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun encode(records: Map<Int, MonthSyncRecord>): String =
        Gson().toJson(State(records.values.sortedByDescending { it.month }))

    /**
     * Rows can be deleted on the server after a complete check, so a cached local signature is
     * never enough proof: every sync must query the server for each month again.
     */
    fun needsCheck(record: MonthSyncRecord?, signature: String): Boolean = true

    /**
     * Months whose stored COMPLETE record still matches the current local calls in that month.
     * A new local call changes the signature, so stale complete months are not trusted.
     */
    fun verifiedMonths(calls: List<CallInfo>, records: Map<Int, MonthSyncRecord>): Set<Int> {
        val byMonth = calls
            .filter { it.dateLong > 0L && it.type in 1..3 }
            .groupBy { SaleCallSync.monthOf(JalaliDate.key(it.dateLong)) }
        val result = HashSet<Int>()
        for ((month, monthCalls) in byMonth) {
            val record = records[month] ?: continue
            if (record.status == STATUS_COMPLETE && record.signature == SaleCallSync.monthSignature(monthCalls)) {
                result.add(month)
            }
        }
        return result
    }
}
