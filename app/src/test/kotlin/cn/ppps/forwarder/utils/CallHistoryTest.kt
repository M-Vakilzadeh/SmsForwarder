package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class CallHistoryTest {

    private fun call(number: String, year: Int, month: Int, day: Int, type: Int = 1): CallInfo {
        val calendar = Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return CallInfo(name = number, number = number, dateLong = calendar.timeInMillis, type = type)
    }

    @Test
    fun mergeStatusPrefersSentThenPendingThenFailed() {
        assertEquals(CallHistory.SENT, CallHistory.mergeStatus(CallHistory.PENDING, CallHistory.SENT))
        assertEquals(CallHistory.PENDING, CallHistory.mergeStatus(CallHistory.FAILED, CallHistory.PENDING))
        assertEquals(CallHistory.FAILED, CallHistory.mergeStatus(CallHistory.NO_RECORD, CallHistory.FAILED))
        assertEquals(CallHistory.NO_RECORD, CallHistory.mergeStatus(CallHistory.NO_RECORD, CallHistory.NO_RECORD))
    }

    @Test
    fun statusOfUsesTheBestDeliveryAttempt() {
        assertEquals(CallHistory.SENT, CallHistory.statusOf(listOf(CallHistory.FAILED, CallHistory.SENT)))
        assertEquals(CallHistory.PENDING, CallHistory.statusOf(listOf(CallHistory.FAILED, CallHistory.PENDING)))
        assertEquals(CallHistory.FAILED, CallHistory.statusOf(listOf(CallHistory.FAILED)))
        assertEquals(CallHistory.FAILED, CallHistory.statusOf(emptyList()))
    }

    @Test
    fun statusOfTreatsBatchSyncedCallsAsSentWithoutLocalLogs() {
        assertEquals(CallHistory.SENT, CallHistory.statusOf(emptyList(), callSynced = true))
        assertEquals(CallHistory.SENT, CallHistory.statusOf(listOf(CallHistory.FAILED), callSynced = true))
    }

    @Test
    fun newestCallsComeFirstAndLocalStatusIsAttached() {
        val older = call("09120000001", 2026, 12, 12)
        val newer = call("09120000002", 2026, 12, 14)
        val local = listOf(
            LocalCallStatus("09120000002", newer.dateLong, CallHistory.SENT),
            LocalCallStatus("09120000001", older.dateLong, CallHistory.FAILED),
        )

        val result = CallHistory.merge(listOf(older, newer), local)

        assertEquals(listOf("09120000002", "09120000001"), result.map { it.info.number })
        assertEquals(CallHistory.SENT, result[0].status)
        assertEquals(CallHistory.FAILED, result[1].status)
    }

    @Test
    fun filtersByJalaliDate() {
        val dayOne = call("09120000001", 2026, 12, 13)
        val dayTwo = call("09120000002", 2026, 12, 14)

        val result = CallHistory.merge(
            listOf(dayOne, dayTwo),
            emptyList(),
            JalaliDate.key(dayTwo.dateLong),
        )

        assertEquals(1, result.size)
        assertEquals("09120000002", result[0].info.number)
    }

    @Test
    fun keepsOnlyEndedCallLogTypesAndSkipsZeroDates() {
        val incoming = call("09120000001", 2026, 12, 14, type = 1)
        val outgoing = call("09120000002", 2026, 12, 14, type = 2)
        val missed = call("09120000003", 2026, 12, 14, type = 3)
        val voiceMail = call("09120000004", 2026, 12, 14, type = 4)
        val noDate = call("09120000005", 2026, 12, 14).copy(dateLong = 0L)

        val result = CallHistory.merge(listOf(voiceMail, missed, outgoing, incoming, noDate), emptyList())

        assertEquals(listOf("09120000001", "09120000002", "09120000003"), result.map { it.info.number }.sorted())
    }
}
