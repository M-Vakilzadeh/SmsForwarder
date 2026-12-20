package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import com.google.gson.annotations.SerializedName
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale

private val SERVER_TIME_PATTERN = Regex("(?:^|[ T])(\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?")

/** One row returned by the read-only sale_call_logs query API. */
data class SaleCallLogRow(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("number") val number: String = "",
    @SerializedName("call_type") val callType: String = "",
    @SerializedName("pdate") val pdate: Int = 0,
    @SerializedName("time") val time: String = "",
    @SerializedName("duration") val duration: Int = 0,
)

/** One call in a batch write request to /webhook/v1/sale-call-logs/batch. */
data class SaleCallBatchRow(
    @SerializedName("number") val number: String = "",
    @SerializedName("call_type") val callType: String = "",
    @SerializedName("contact_name") val contactName: String = "",
    @SerializedName("pdate") val pdate: Int = 0,
    @SerializedName("time") val time: String = "",
    @SerializedName("duration") val duration: Int = 0,
    @SerializedName("ring_wait") val ringWait: Int = 0,
)

data class SaleCallBatchRequest(
    @SerializedName("user") val user: String = "",
    @SerializedName("expert_phone") val expertPhone: String = "",
    @SerializedName("calls") val calls: List<SaleCallBatchRow> = emptyList(),
)

data class SaleCallSyncProgress(
    val phase: String = SaleCallSync.PHASE_IDLE,
    val currentMonth: Int = 0,
    val monthIndex: Int = 0,
    val monthsTotal: Int = 0,
    val batchIndex: Int = 0,
    val batchTotal: Int = 0,
    val batchSize: Int = 0,
    val sentCalls: Int = 0,
    val totalMissing: Int = 0,
)

/**
 * Matches the phone call log with rows stored in the server's sale_call_logs table.
 *
 * Matching uses the fields both sides can derive deterministically from the existing ingest
 * format: normalized number + Jalali pdate + local HH:mm:ss wall-clock time.
 */
object SaleCallSync {

    const val BATCH_SIZE = 200
    private const val MAX_PAGES = 40

    const val PHASE_IDLE = "idle"
    const val PHASE_CHECKING = "checking"
    const val PHASE_SENDING = "sending"
    const val PHASE_DONE = "done"
    const val PHASE_FAILED = "failed"

    fun normalizeNumber(raw: String): String {
        val ascii = DigitsUtils.toAsciiDigits(raw)
        var digits = ascii.filter { it.isDigit() }
        if (digits.isEmpty()) return ascii.trim()
        if (digits.startsWith("0098")) digits = digits.substring(4)
        else if (digits.startsWith("98") && digits.length >= 12) digits = digits.substring(2)
        if (!digits.startsWith("0") && digits.length == 10 && digits.startsWith("9")) {
            digits = "0$digits"
        }
        return digits
    }

    fun localTime(millis: Long): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            calendar.get(Calendar.SECOND),
        )
    }

    fun matchKey(number: String, pdate: Int, time: String): String =
        normalizeNumber(number) + "|" + pdate + "|" + normalizeTime(time)

    /** Normalizes server/local time variants to HH:mm:ss so seconds or leading zeros cannot break matching. */
    fun normalizeTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val match = SERVER_TIME_PATTERN.find(trimmed) ?: return trimmed
        val hour = match.groupValues[1].toIntOrNull() ?: return trimmed
        val minute = match.groupValues[2].toIntOrNull() ?: return trimmed
        val second = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59 || second !in 0..59) return trimmed
        return String.format(Locale.US, "%02d:%02d:%02d", hour, minute, second)
    }

    fun monthOf(pdate: Int): Int = pdate / 100

    fun monthLabel(month: Int): String =
        String.format(Locale.US, "%04d/%02d", month / 100, month % 100)

    fun monthRange(month: Int): Pair<Int, Int> = (month * 100 + 1) to (month * 100 + 31)

    fun monthSignature(calls: List<CallInfo>): String {
        val canonical = calls
            .sortedWith(compareBy<CallInfo> { it.dateLong }.thenBy { it.number }.thenBy { it.type }.thenBy { it.duration })
            .joinToString("|") { call -> call.number + "@" + call.dateLong + "#" + call.type + ":" + call.duration }
        val digest = MessageDigest.getInstance("MD5").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> String.format(Locale.US, "%02x", byte) }
    }

    fun toBatchRow(call: CallInfo): SaleCallBatchRow {
        val seconds = call.duration.coerceAtLeast(0)
        val callType = when (call.type) {
            1 -> if (seconds >= 1) "تماس ورودی پایان‌یافته" else "In Ended - Missed"
            2 -> if (seconds >= 1) "تماس خروجی پایان‌یافته" else "خروجی - بی‌پاسخ"
            3 -> "از دست‌ رفته"
            else -> "از دست‌ رفته"
        }
        val duration = if (call.type == 3) 0 else seconds
        val ringWait = if (call.type == 3) seconds else 0
        return SaleCallBatchRow(
            number = normalizeNumber(call.number),
            callType = callType,
            contactName = call.name.trim(),
            pdate = JalaliDate.key(call.dateLong),
            time = localTime(call.dateLong),
            duration = duration,
            ringWait = ringWait,
        )
    }

    private fun partitionCalls(
        calls: List<CallInfo>,
        serverRows: List<SaleCallLogRow>,
    ): Pair<List<CallInfo>, List<CallInfo>> {
        val counts = HashMap<String, Int>()
        for (row in serverRows) {
            val key = matchKey(row.number, row.pdate, row.time)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val present = ArrayList<CallInfo>()
        val missing = ArrayList<CallInfo>()
        for (call in calls) {
            if (call.dateLong <= 0L || call.type !in 1..3) continue
            val key = matchKey(call.number, JalaliDate.key(call.dateLong), localTime(call.dateLong))
            val remaining = counts[key] ?: 0
            if (remaining > 0) {
                counts[key] = remaining - 1
                present.add(call)
            } else {
                missing.add(call)
            }
        }
        return present to missing
    }

    /** Local calls already stored on the server, in original order and matched as a multiset. */
    fun findPresentCalls(calls: List<CallInfo>, serverRows: List<SaleCallLogRow>): List<CallInfo> =
        partitionCalls(calls, serverRows).first

    /**
     * Returns the local calls (in original order) that have no matching row on the server.
     * Identical local duplicates are matched as a multiset against the server rows.
     */
    fun findMissingCalls(calls: List<CallInfo>, serverRows: List<SaleCallLogRow>): List<CallInfo> =
        partitionCalls(calls, serverRows).second

    /**
     * Returns one result per local ended call, keyed by base key + occurrence. True means a
     * matching row exists in sale_call_logs.
     */
    fun reconcile(calls: List<CallInfo>, serverRows: List<SaleCallLogRow>): Map<String, Boolean> {
        val counts = HashMap<String, Int>()
        for (row in serverRows) {
            val key = matchKey(row.number, row.pdate, row.time)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val result = LinkedHashMap<String, Boolean>()
        val occurrences = HashMap<String, Int>()
        for (call in calls) {
            if (call.dateLong <= 0L || call.type !in 1..3) continue
            val localKey = matchKey(call.number, JalaliDate.key(call.dateLong), localTime(call.dateLong))
            val remaining = counts[localKey] ?: 0
            val baseKey = CallSyncPlanner.key(call.number, call.dateLong)
            val occurrence = occurrences[baseKey] ?: 0
            occurrences[baseKey] = occurrence + 1
            result[baseKey + "#" + occurrence] = remaining > 0
            if (remaining > 0) counts[localKey] = remaining - 1
        }
        return result
    }
}
