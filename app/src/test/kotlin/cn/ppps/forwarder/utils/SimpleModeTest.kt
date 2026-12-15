package cn.ppps.forwarder.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleModeTest {

    @Test
    fun defaultModeIsSimple() {
        assertTrue(SimpleMode.DEFAULT)
    }

    //Fresh installs and every update start on simple mode
    @Test
    fun freshInstallAndEveryUpdateResetToSimple() {
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 0, currentVersionCode = 61))
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 59, currentVersionCode = 60))
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 60, currentVersionCode = 61))
        assertTrue(SimpleMode.shouldResetOnUpdate(lastVersionCode = 61, currentVersionCode = 62))
    }

    //Restarting the same version keeps the user's expert mode choice
    @Test
    fun sameVersionLaunchKeepsUserChoice() {
        assertFalse(SimpleMode.shouldResetOnUpdate(lastVersionCode = 61, currentVersionCode = 61))
        assertFalse(SimpleMode.shouldResetOnUpdate(lastVersionCode = 62, currentVersionCode = 61))
    }
}
