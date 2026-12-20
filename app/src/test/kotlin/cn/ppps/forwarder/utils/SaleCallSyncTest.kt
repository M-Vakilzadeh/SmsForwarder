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
    fun matchKey_normalizesServerTimeFormats() {
        val expected = SaleCallSync.matchKey("09120000001", 14050924, "09:05:07")
        assertEquals(expected, SaleCallSync.matchKey("+98 912 000 0001", 14050924, "9:05:07"))
        assertEquals(expected, SaleCallSync.matchKey("09120000001", 14050924, "09:05:07.000"))
        assertEquals(expected, SaleCallSync.matchKey("09120000001", 14050924, "2026-12-16T09:05:07"))
    }

    @Test
    fun parsePage_toleratesNullRowFields() {
        val page = SaleCallLogsApi.parsePage(
            """{"ok":true,"rows":[{"id":null,"number":null,"call_type":null,"pdate":null,"time":null,"duration":null}],"has_more":false}"""
        )
        assertEquals(1, page.rows.size)
        assertEquals("", page.rows[0].number)
        assertEquals("", page.rows[0].time)
        assertEquals("", page.rows[0].callType)
        assertEquals(0, page.rows[0].pdate)
        assertEquals(0, page.rows[0].duration)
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

    @Test
    fun monthHelpers_groupAndLabelJalaliMonths() {
        assertEquals(140509, SaleCallSync.monthOf(14050924))
        assertEquals("1405/09", SaleCallSync.monthLabel(140509))
        assertEquals(14050901 to 14050931, SaleCallSync.monthRange(140509))
    }

    @Test
    fun toBatchRow_mapsCallTypesAndDurationsLikeTheIngestWorkflow() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val incoming = SaleCallSync.toBatchRow(call("+989120000001", millis, type = 1, duration = 42).copy(name = "Ali"))
        assertEquals("09120000001", incoming.number)
        assertEquals("تماس ورودی پایان‌یافته", incoming.callType)
        assertEquals("Ali", incoming.contactName)
        assertEquals(42, incoming.duration)
        assertEquals(0, incoming.ringWait)
        assertEquals("09:05:07", incoming.time)

        val missed = SaleCallSync.toBatchRow(call("09120000002", millis, type = 3, duration = 12))
        assertEquals("از دست‌ رفته", missed.callType)
        assertEquals(0, missed.duration)
        assertEquals(12, missed.ringWait)

        val outgoingNoAnswer = SaleCallSync.toBatchRow(call("09120000003", millis, type = 2, duration = 0))
        assertEquals("خروجی - بی‌پاسخ", outgoingNoAnswer.callType)

        val incomingNoAnswer = SaleCallSync.toBatchRow(call("09120000004", millis, type = 1, duration = 0))
        assertEquals("In Ended - Missed", incomingNoAnswer.callType)
    }

    @Test
    fun findPresentCalls_returnsCallsAlreadyOnServerAndRespectsDuplicates() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val first = call("+989120000001", millis)
        val duplicate = call("09120000001", millis)
        val missing = call("09120000002", millis + 1000)
        val rows = listOf(
            SaleCallLogRow(
                number = "09120000001",
                pdate = JalaliDate.key(millis),
                time = "09:05:07",
            )
        )

        val present = SaleCallSync.findPresentCalls(listOf(first, duplicate, missing), rows)

        assertEquals(listOf(first), present)
    }

    @Test
    fun findMissingCalls_returnsLocalCallsNotPresentOnServer() {
        val millisOne = millisAt(2026, 12, 16, 9, 5, 7)
        val millisTwo = millisAt(2026, 12, 16, 10, 6, 8)
        val present = call("09120000001", millisOne)
        val missing = call("09120000002", millisTwo)
        val rows = listOf(
            SaleCallLogRow(
                number = "09120000001",
                pdate = JalaliDate.key(millisOne),
                time = "09:05:07",
            )
        )

        val result = SaleCallSync.findMissingCalls(listOf(present, missing), rows)

        assertEquals(listOf("09120000002"), result.map { it.number })
    }

    @Test
    fun monthSignature_isStableAndChangesWhenCallsChange() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val first = call("09120000001", millis)
        val second = call("09120000002", millis + 1000)

        assertEquals(SaleCallSync.monthSignature(listOf(first, second)), SaleCallSync.monthSignature(listOf(second, first)))
        assertFalse(SaleCallSync.monthSignature(listOf(first)) == SaleCallSync.monthSignature(listOf(first, second)))
    }

    @Test
    fun monthStore_roundTripAndNeedsCheck() {
        val millis = millisAt(2026, 12, 16, 9, 5, 7)
        val calls = listOf(call("09120000001", millis))
        val signature = SaleCallSync.monthSignature(calls)
        val records = mapOf(
            140509 to MonthSyncRecord(
                month = 140509,
                localCount = 1,
                missingCount = 0,
                status = SaleCallMonths.STATUS_COMPLETE,
                signature = signature,
                checkedAt = 123L,
            )
        )

        val parsed = SaleCallMonths.parse(SaleCallMonths.encode(records))
        assertEquals(records, parsed)
        //A cached complete month must still be verified: server rows can be deleted later
        assertTrue(SaleCallMonths.needsCheck(parsed[140509], signature))
        assertTrue(SaleCallMonths.needsCheck(parsed[140509], "different"))
        assertTrue(SaleCallMonths.needsCheck(parsed[140510], signature))
        assertEquals(setOf(140509), SaleCallMonths.verifiedMonths(calls, parsed))
    }

    @Test
    fun batchApi_buildsRequestAndParsesResponse() {
        assertEquals(
            "https://n8n.example.ir/webhook/v1/sale-call-logs/batch",
            SaleCallLogsApi.batchEndpointUrl("https://n8n.example.ir/webhook/datasender"),
        )
        val row = SaleCallBatchRow(
            number = "09120000001",
            callType = "از دست‌ رفته",
            contactName = "Ali",
            pdate = 14050924,
            time = "09:05:07",
            duration = 0,
            ringWait = 12,
        )
        val body = SaleCallLogsApi.buildBatchRequestBody("علی", listOf(row), "09123456789")
        assertTrue(body.contains("\"user\":\"علی\""))
        assertTrue(body.contains("\"expert_phone\":\"09123456789\""))
        assertTrue(body.contains("\"call_type\":\"از دست‌ رفته\""))
        assertTrue(body.contains("\"ring_wait\":12"))

        val parsed = SaleCallLogsApi.parseBatchResponse("""{"ok":true,"received":2,"inserted":1,"skipped_existing":1}""")
        assertEquals(2, parsed.received)
        assertEquals(1, parsed.inserted)
        assertEquals(1, parsed.skippedExisting)
    }
}
