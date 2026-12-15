package cn.ppps.forwarder.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeTest {

    @Test
    fun defaultModeIsSimple() {
        assertTrue(SimpleMode.DEFAULT)
    }

    //Fresh installs and phones updating from a build that could stay stuck in expert mode start simple once
    @Test
    fun freshInstallAndOldUpgradeResetToSimple() {
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 0, currentVersionCode = SimpleMode.RESET_VERSION_CODE))
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 59, currentVersionCode = SimpleMode.RESET_VERSION_CODE))
    }

    //After that reset, choosing expert mode is kept across restarts and later updates
    @Test
    fun laterLaunchesAndUpdatesKeepUserChoice() {
        assertFalse(SimpleMode.shouldResetOnUpdate(lastVersionCode = 60, currentVersionCode = 60))
        assertFalse(SimpleMode.shouldResetOnUpdate(lastVersionCode = 60, currentVersionCode = 61))
        assertFalse(SimpleMode.shouldResetOnUpdate(lastVersionCode = 61, currentVersionCode = 62))
    }
}
