package cn.ppps.forwarder.utils

/**
 * Simple mode is the default UI. Every app update puts the device back on simple mode, so phones
 * that saved expert mode (or stay on it from an older build) always start simple after updating.
 */
object SimpleMode {
    const val DEFAULT = true

    fun shouldResetOnUpdate(lastVersionCode: Int, currentVersionCode: Int): Boolean =
        currentVersionCode > lastVersionCode
}
