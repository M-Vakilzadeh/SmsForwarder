package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncThrottleTest {

    @Test
    fun firstRequestIsAlwaysAllowed() {
        assertTrue(SyncThrottle.shouldRequest(lastRequestAt = 0L, now = 1_000_000L, minIntervalMs = 30_000L))
    }

    @Test
    fun tenRapidClicksOnlyAllowOneRequest() {
        val interval = 30_000L
        var lastRequestAt = 0L
        var allowed = 0
        for (click in 0 until 10) {
            val now = 1_000_000L + click * 100L
            if (SyncThrottle.shouldRequest(lastRequestAt, now, interval)) {
                allowed++
                lastRequestAt = now
            }
        }
        assertEquals(1, allowed)
    }

    @Test
    fun requestIsBlockedBeforeTheIntervalElapses() {
        assertFalse(SyncThrottle.shouldRequest(lastRequestAt = 1_000_000L, now = 1_029_999L, minIntervalMs = 30_000L))
    }

    @Test
    fun requestIsAllowedAfterTheIntervalElapses() {
        assertTrue(SyncThrottle.shouldRequest(lastRequestAt = 1_000_000L, now = 1_030_000L, minIntervalMs = 30_000L))
    }

    @Test
    fun clockRollbackDoesNotBlockSyncForever() {
        assertTrue(SyncThrottle.shouldRequest(lastRequestAt = 2_000_000L, now = 1_000_000L, minIntervalMs = 30_000L))
    }

    @Test
    fun remainingSecondsIsZeroWhenRequestIsAllowed() {
        assertEquals(0L, SyncThrottle.remainingSeconds(lastRequestAt = 0L, now = 1_000_000L, minIntervalMs = 30_000L))
        assertEquals(0L, SyncThrottle.remainingSeconds(lastRequestAt = 1_000_000L, now = 1_030_000L, minIntervalMs = 30_000L))
    }

    @Test
    fun remainingSecondsCountsDownDuringCooldown() {
        assertEquals(30L, SyncThrottle.remainingSeconds(lastRequestAt = 1_000_000L, now = 1_000_000L, minIntervalMs = 30_000L))
        assertEquals(15L, SyncThrottle.remainingSeconds(lastRequestAt = 1_000_000L, now = 1_015_000L, minIntervalMs = 30_000L))
    }

    @Test
    fun remainingSecondsRoundsUpPartialSeconds() {
        assertEquals(1L, SyncThrottle.remainingSeconds(lastRequestAt = 1_000_000L, now = 1_029_999L, minIntervalMs = 30_000L))
        assertEquals(1L, SyncThrottle.remainingSeconds(lastRequestAt = 1_000_000L, now = 1_029_001L, minIntervalMs = 30_000L))
    }
}
