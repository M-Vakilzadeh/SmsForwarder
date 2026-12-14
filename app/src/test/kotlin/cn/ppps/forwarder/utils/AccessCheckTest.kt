package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessCheckTest {

    @Test
    fun listsOnlyMissingItemsInTheStableOrder() {
        val missing = AccessCheck.missing(
            runtime = mapOf(
                AccessId.NOTIFICATIONS to true,
                AccessId.PHONE_STATE to false,
                AccessId.CALL_LOG to true,
                AccessId.CONTACTS to false,
            ),
            batteryGranted = false,
            cactusEnabled = true,
            autostartConfirmed = false,
            restrictedConfirmed = true,
        )

        assertEquals(
            listOf(AccessId.PHONE_STATE, AccessId.CONTACTS, AccessId.BATTERY, AccessId.AUTOSTART),
            missing,
        )
    }

    @Test
    fun returnsEmptyWhenEverythingIsGranted() {
        val missing = AccessCheck.missing(
            runtime = AccessId.values().filter { it in AccessCheck.RUNTIME_IDS }.associateWith { true },
            batteryGranted = true,
            cactusEnabled = true,
            autostartConfirmed = true,
            restrictedConfirmed = true,
        )

        assertEquals(emptyList<AccessId>(), missing)
    }
}
