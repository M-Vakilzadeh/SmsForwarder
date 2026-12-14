package cn.ppps.forwarder.utils

import android.Manifest

/**
 * Splits the permissions requested for call forwarding into required and optional ones.
 *
 * READ_PHONE_NUMBERS only fills in the SIM number (it can also be typed in the settings) and the
 * overlay permission only affects the call-note popup. Phones that refuse those were reported as a
 * failed "Forward Calls Log" on every app open, although forwarding itself worked.
 */
object CallPermissionPolicy {

    val ESSENTIAL: List<String> = listOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS,
    )

    fun optional(enablePhone: Boolean, callNotePopup: Boolean): List<String> {
        val permissions = mutableListOf<String>()
        if (enablePhone) permissions.add(Manifest.permission.READ_PHONE_NUMBERS)
        if (callNotePopup) permissions.add(Manifest.permission.SYSTEM_ALERT_WINDOW)
        return permissions
    }

    /** Refused permissions that actually break forwarding; empty when only optional ones failed. */
    fun deniedEssential(denied: Collection<String>): List<String> =
        ESSENTIAL.filter { it in denied }
}
