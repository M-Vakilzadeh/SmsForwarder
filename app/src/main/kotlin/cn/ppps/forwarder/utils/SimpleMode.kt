package cn.ppps.forwarder.utils

/**
 * Simple mode is the default UI. Devices updating from builds before the one-time reset may have
 * expert mode saved from the old broken switch, so they are put back on simple once.
 */
object SimpleMode {
    const val DEFAULT = true

    //Must match the version_code that ships the one-time reset
    const val RESET_VERSION_CODE = 60

    fun shouldResetOnUpdate(lastVersionCode: Int, currentVersionCode: Int): Boolean =
        lastVersionCode < RESET_VERSION_CODE && currentVersionCode >= RESET_VERSION_CODE
}
