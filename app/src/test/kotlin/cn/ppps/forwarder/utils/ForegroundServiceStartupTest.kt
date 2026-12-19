package cn.ppps.forwarder.utils

import cn.ppps.forwarder.service.ForegroundService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Android 8+ kills an app that calls startForegroundService() without a matching startForeground()
 * within a few seconds (ForegroundServiceDidNotStartInTimeException on Android 12+). Every intent
 * that can create the service must promote it to the foreground when it is not running yet.
 */
class ForegroundServiceStartupTest {

    @Test
    fun updateNotificationIntentMustPromoteToForeground() {
        assertTrue(ForegroundService.needsForegroundPromotion(ACTION_UPDATE_NOTIFICATION, false))
    }

    @Test
    fun startIntentMustPromoteToForeground() {
        assertTrue(ForegroundService.needsForegroundPromotion(ACTION_START, false))
    }

    @Test
    fun stickyRestartWithNullIntentMustPromoteToForeground() {
        assertTrue(ForegroundService.needsForegroundPromotion(null, false))
    }

    @Test
    fun stopIntentMustNotPromoteToForeground() {
        assertFalse(ForegroundService.needsForegroundPromotion(ACTION_STOP, false))
    }

    @Test
    fun alreadyRunningServiceMustNotBePromotedAgain() {
        assertFalse(ForegroundService.needsForegroundPromotion(ACTION_UPDATE_NOTIFICATION, true))
        assertFalse(ForegroundService.needsForegroundPromotion(ACTION_START, true))
    }
}
