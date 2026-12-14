package cn.ppps.forwarder.utils

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallPermissionPolicyTest {

    @Test
    fun forwardingNeedsPhoneStateCallLogAndContacts() {
        assertEquals(
            listOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CONTACTS,
            ),
            CallPermissionPolicy.ESSENTIAL
        )
    }

    @Test
    fun simNumberAndOverlayAreOptional() {
        val optional = CallPermissionPolicy.optional(enablePhone = true, callNotePopup = true)
        assertTrue(optional.contains(Manifest.permission.READ_PHONE_NUMBERS))
        assertTrue(optional.contains(Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertFalse(CallPermissionPolicy.ESSENTIAL.contains(Manifest.permission.READ_PHONE_NUMBERS))
        assertFalse(CallPermissionPolicy.ESSENTIAL.contains(Manifest.permission.SYSTEM_ALERT_WINDOW))
    }

    @Test
    fun disabledFeaturesAskForNothing() {
        assertEquals(emptyList<String>(), CallPermissionPolicy.optional(enablePhone = false, callNotePopup = false))
        assertEquals(
            listOf(Manifest.permission.READ_PHONE_NUMBERS),
            CallPermissionPolicy.optional(enablePhone = true, callNotePopup = false)
        )
    }

    @Test
    fun refusingTheSimNumberIsNotAFailure() {
        assertEquals(
            emptyList<String>(),
            CallPermissionPolicy.deniedEssential(setOf(Manifest.permission.READ_PHONE_NUMBERS))
        )
    }

    @Test
    fun refusingACallPermissionIsReported() {
        assertEquals(
            listOf(Manifest.permission.READ_CALL_LOG),
            CallPermissionPolicy.deniedEssential(
                setOf(Manifest.permission.READ_PHONE_NUMBERS, Manifest.permission.READ_CALL_LOG)
            )
        )
    }
}
