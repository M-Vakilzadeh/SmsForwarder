package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class CallSyncPlannerTest {

    private fun call(number: String, date: Long, type: Int = 1) =
        CallInfo(name = number, number = number, dateLong = date, type = type)

    @Test
    fun selectsOnlyCallsThatHaveNoLocalRecordYet() {
        val alreadySent = call("09120000001", 1_000L)
        val alreadyPending = call("09120000002", 2_000L)
        val brandNew = call("09120000003", 3_000L)
        val local = listOf(
            LocalCallStatus(alreadySent.number, alreadySent.dateLong, CallHistory.SENT),
            LocalCallStatus(alreadyPending.number, alreadyPending.dateLong, CallHistory.PENDING),
        )

        val selected = CallSyncPlanner.selectNewCalls(
            listOf(alreadySent, alreadyPending, brandNew), local, since = 0L, enabledTypes = setOf(1, 2, 3)
        )

        assertEquals(listOf("09120000003"), selected.map { it.number })
    }

    @Test
    fun respectsTheSinceWindowAndEnabledCallTypes() {
        val tooOld = call("09120000001", 500L)
        val incoming = call("09120000002", 1_500L, type = 1)
        val outgoing = call("09120000003", 1_600L, type = 2)
        val notEnabled = call("09120000004", 1_700L, type = 3)

        val selected = CallSyncPlanner.selectNewCalls(
            listOf(tooOld, incoming, outgoing, notEnabled), emptyList(), since = 1_000L, enabledTypes = setOf(1, 2)
        )

        assertEquals(listOf("09120000002", "09120000003"), selected.map { it.number }.sorted())
    }

    //First sync after setup must reach calls far older than the routine window; later syncs keep the routine window
    @Test
    fun firstSyncAfterSetupScansTheWholeCallLog() {
        val ancient = call("09120000001", 500L)
        val selected = CallSyncPlanner.selectNewCalls(
            listOf(ancient), emptyList(),
            since = CallSyncPlanner.scanStart(seeded = false, now = 1_000_000L, routineWindowMillis = 100_000L),
            enabledTypes = setOf(1)
        )

        assertEquals(listOf("09120000001"), selected.map { it.number })
        assertEquals(Int.MAX_VALUE, CallSyncPlanner.scanLimit(seeded = false, routineLimit = 500))
    }

    @Test
    fun routineSyncKeepsTheLookingBackWindowAndRowLimit() {
        assertEquals(900_000L, CallSyncPlanner.scanStart(seeded = true, now = 1_000_000L, routineWindowMillis = 100_000L))
        assertEquals(500, CallSyncPlanner.scanLimit(seeded = true, routineLimit = 500))
    }
}
