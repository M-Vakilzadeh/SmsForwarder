package cn.ppps.forwarder.utils

import cn.ppps.forwarder.workers.HeartbeatOutcome
import cn.ppps.forwarder.workers.serverReachable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncServerReachableTest {

    @Test
    fun onlyAConfirmedServerResponseCountsAsSyncSuccess() {
        assertTrue(HeartbeatOutcome.SUCCESS.serverReachable())
        assertFalse(HeartbeatOutcome.RETRY.serverReachable())
        assertFalse(HeartbeatOutcome.GAVE_UP.serverReachable())
    }
}
