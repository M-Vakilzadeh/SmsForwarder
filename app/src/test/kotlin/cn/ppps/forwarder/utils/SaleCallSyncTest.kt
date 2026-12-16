package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SaleCallSyncTest {

    private fun call(number: String, millis: Long, type: Int = 1, duration: Int = 30): CallInfo =
        CallInfo(name = "", number = number, dateLong = millis, duration = duration, type = type)

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun endpointUrl_usesServerBaseAndNewApiPath() {
        assertEquals(
            "https://n8n.example.ir/webhook/v1/sale-call-logs",
            SaleCallLogsApi.endpointUrl("https://n8n.example.ir/webhook/datasender"),
        )
        assertEquals(
            "https://n8n.example.ir/webhook/v1/sale-call-logs",
            SaleCallLogsApi.endpointUrl("https://n8n.example.ir/webhook/datasender/"),
        )
        assertEquals("", SaleCallLogsApi.endpointUrl(""))
    }

    @Test
    fun normalizeNumber_handlesIranPrefixesAndPersianDigits() {
        assertEquals("09120000001", SaleCallSync.normalizeNumber("09120000001"))
        assertEquals("09120000001", SaleCallSync.normalizeNumber("+98 912 000 0001"))
        assertEquals("09120000001", SaleCallSync.normalizeNumber("00989120000001"))
        assertEquals("09120000001", SaleCallSync.normalizeNumber("۰۹۱۲ ۰۰۰ ۰۰۰۱"))
        assertEquals("09120000001", SaleCallSync.normalizeNumber("9120000001"))
    }

    @Test
    fun localTime_includesSeconds() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        assertEquals("09:05:07", SaleCallSync.localTime(millis))
    }

    @Test
    fun reconcile_marksCallsFoundOnServerAndMissingOnes() {
        val syncedMillis = millisAt(2026, 12, 16, 9, 5, 7)
        val missingMillis = millisAt(2026, 12, 16, 10, 6, 8)
        val synced = call("+989120000001", syncedMillis)
        val missing = call("09120000002", missingMillis)
        val rows = listOf(
            SaleCallLogRow(
                id = 1,
                number = "09120000001",
                pdate = JalaliDate.key(syncedMillis),
                time = "09:05:07",
                duration = 30,
                callType = "in",
            )
        )

        val result = SaleCallSync.reconcile(listOf(synced, missing), rows)

        assertTrue(result[CallSyncPlanner.key(synced.number, synced.dateLong) + "#0"] == true)
        assertFalse(result[CallSyncPlanner.key(missing.number, missing.dateLong) + "#0"] == true)
        assertEquals(1, result.values.count { it })
    }

    @Test
    fun reconcile_countsDuplicateCallsSeparately() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val first = call("09120000001", millis)
        val second = call("09120000001", millis)
        val oneServerRow = listOf(
            SaleCallLogRow(
                number = "09120000001",
                pdate = JalaliDate.key(millis),
                time = "09:05:07",
            )
        )

        val result = SaleCallSync.reconcile(listOf(first, second), oneServerRow)
        val values = result.values.toList()
        assertEquals(1, values.count { it })
        assertEquals(1, values.count { !it })
    }

    @Test
    fun parsePage_readsRowsAndPagination() {
        val body = """
            {
              "ok": true,
              "total": 2,
              "count": 1,
              "has_more": true,
              "next_cursor": "14050924|14:57:38|96089",
              "rows": [
                {
                  "id": 96089,
                  "number": "09185709863",
                  "call_type": "تماس ورودی پایان‌یافته",
                  "pdate": 14050924,
                  "time": "14:57:38",
                  "duration": 165,
                  "ring_wait": null,
                  "receive_time": null
                }
              ]
            }
        """.trimIndent()

        val page = SaleCallLogsApi.parsePage(body)

        assertEquals(1, page.rows.size)
        assertEquals("09185709863", page.rows[0].number)
        assertEquals(14050924, page.rows[0].pdate)
        assertEquals("14:57:38", page.rows[0].time)
        assertTrue(page.hasMore)
        assertEquals("14050924|14:57:38|96089", page.nextCursor)
    }

    @Test
    fun parsePage_rejectsErrorResponse() {
        var failed = false
        try {
            SaleCallLogsApi.parsePage("""{"ok":false,"error":"user is required"}""")
        } catch (e: IllegalArgumentException) {
            failed = true
            assertEquals("user is required", e.message)
        }
        assertTrue(failed)
    }

    @Test
    fun callHistory_mergeCarriesServerVerification() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val localCall = call("09120000001", millis)
        val key = CallSyncPlanner.key(localCall.number, localCall.dateLong) + "#0"

        val merged = CallHistory.merge(
            listOf(localCall),
            emptyList(),
            serverVerification = mapOf(key to true),
        )

        assertEquals(1, merged.size)
        assertEquals(true, merged[0].serverVerified)
    }

    @Test
    fun buildRequestBody_includesRangeAndOptionalCursor() {
        val first = SaleCallLogsApi.buildRequestBody("علی", 14050920, 14050926, null)
        assertTrue(first.contains("\"user\":\"علی\""))
        assertTrue(first.contains("\"from_pdate\":14050920"))
        assertTrue(first.contains("\"to_pdate\":14050926"))
        assertFalse(first.contains("cursor"))

        val next = SaleCallLogsApi.buildRequestBody("علی", 14050920, 14050926, "14050924|14:57:38|96089")
        assertTrue(next.contains("\"cursor\":\"14050924|14:57:38|96089\""))
    }
}
