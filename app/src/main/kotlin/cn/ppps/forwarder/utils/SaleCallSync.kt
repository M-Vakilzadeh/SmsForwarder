package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import com.google.gson.annotations.SerializedName
import java.util.Calendar
import java.util.Locale

/** One row returned by the read-only sale_call_logs query API. */
data class SaleCallLogRow(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("number") val number: String = "",
    @SerializedName("call_type") val callType: String = "",
    @SerializedName("pdate") val pdate: Int = 0,
    @SerializedName("time") val time: String = "",
    @SerializedName("duration") val duration: Int = 0,
)

/**
 * Matches the phone call log with rows stored in the server's sale_call_logs table.
 *
 * The ingest path is unchanged, so the server stores the normalized number, the Jalali date
 * (pdate) and the local wall-clock time (HH:mm:ss) of the call. Matching uses those fields with a
 * normalized number and the same Jalali/wall-clock conversion used by the app.
 */
object SaleCallSync {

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
        normalizeNumber(number) + "|" + pdate + "|" + time.trim()

    /**
     * Returns one result per local ended call, keyed by [CallSyncPlanner.key]. True means a matching
     * row exists in sale_call_logs. Identical local duplicates are treated as a multiset so a server
     * row is never counted twice.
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
