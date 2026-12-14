package cn.ppps.forwarder.utils

/**
 * Values shown at the top of the simple screen.
 *
 * The base URL is not bundled in the app: it is typed by the person during setup and is derived here
 * from the already stored webhook addresses, so it is never duplicated in another preference.
 */
object ServerInfo {

    private const val WEBHOOK_PATH = "/webhook"

    fun baseUrl(callNoteUrl: String, netAlertUrl: String): String {
        val url = listOf(callNoteUrl, netAlertUrl).firstOrNull { it.isNotBlank() }?.trim() ?: return ""
        val index = url.indexOf(WEBHOOK_PATH)
        val base = if (index > 0) url.substring(0, index) else url
        return base.trimEnd('/')
    }

    fun deviceName(name: String): String = name.trim().ifEmpty { "Unknown device" }
}
