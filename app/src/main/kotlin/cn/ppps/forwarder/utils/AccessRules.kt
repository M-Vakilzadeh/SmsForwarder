package cn.ppps.forwarder.utils

/** Required access items shown on the simple screen and in the setup dialog. */
enum class AccessId {
    NOTIFICATIONS,
    PHONE_STATE,
    CALL_LOG,
    CONTACTS,
    BATTERY,
    AUTOSTART,
    CACTUS,
    RESTRICTED,
}

/**
 * Pure part of the access check: which required items are still missing. The Android-specific
 * checks live in [AccessCheck].
 */
object AccessRules {

    val ORDER = listOf(
        AccessId.NOTIFICATIONS,
        AccessId.PHONE_STATE,
        AccessId.CALL_LOG,
        AccessId.CONTACTS,
        AccessId.BATTERY,
        AccessId.AUTOSTART,
        AccessId.CACTUS,
        AccessId.RESTRICTED,
    )

    fun missing(
        runtime: Map<AccessId, Boolean>,
        batteryGranted: Boolean,
        cactusEnabled: Boolean,
        autostartConfirmed: Boolean,
        restrictedConfirmed: Boolean,
    ): List<AccessId> = ORDER.filter { id ->
        when (id) {
            AccessId.NOTIFICATIONS, AccessId.PHONE_STATE, AccessId.CALL_LOG, AccessId.CONTACTS ->
                runtime[id] != true
            AccessId.BATTERY -> !batteryGranted
            AccessId.AUTOSTART -> !autostartConfirmed
            AccessId.CACTUS -> !cactusEnabled
            AccessId.RESTRICTED -> !restrictedConfirmed
        }
    }
}
