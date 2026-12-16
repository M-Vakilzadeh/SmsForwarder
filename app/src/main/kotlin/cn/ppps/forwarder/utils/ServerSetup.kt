package cn.ppps.forwarder.utils

import cn.ppps.forwarder.core.Core
import com.google.gson.JsonParser

/**
 * Changes the device name and the server base URL from the simple UI.
 *
 * The base URL is not stored on its own: it is derived from the saved webhook addresses, so changing it
 * means moving every saved address to the new host. The webhook senders need this too, including the copy
 * embedded in each rule (senderList) because that is the copy the send workers read.
 */
object ServerSetup {

    private const val TAG = "ServerSetup"

    //Trims the name and rejects a blank value; returns null so callers can show a validation error
    fun validName(raw: String): String? = raw.trim().ifEmpty { null }

    //Returns the new trimmed name, or the current name when the input is blank
    fun renamed(raw: String, current: String): String = validName(raw) ?: current

    //Changes only the device name; server addresses stay untouched
    fun rename(raw: String) {
        SettingUtils.extraDeviceMark = renamed(raw, SettingUtils.extraDeviceMark)
        Thread { SharedPreference.preference.edit().commit() }.start()
    }

    //Moves an address that sits under oldBase to newBase, keeping its path and query; other hosts stay as they are
    fun rebaseUrl(url: String, oldBase: String, newBase: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || oldBase.isBlank()) return trimmed
        if (!trimmed.startsWith(oldBase, ignoreCase = true)) return trimmed
        return newBase + trimmed.substring(oldBase.length)
    }

    //Rewrites the webServer field of a sender's JSON setting; unrelated servers and non-JSON settings are returned unchanged
    fun rebaseSenderSetting(json: String, oldBase: String, newBase: String): String {
        if (oldBase.isBlank()) return json
        return try {
            val obj = JsonParser.parseString(json)
            if (!obj.isJsonObject) return json
            val element = obj.asJsonObject
            val webServer = element.get("webServer")?.takeIf { it.isJsonPrimitive }?.asString ?: return json
            val rebased = rebaseUrl(webServer, oldBase, newBase)
            if (rebased == webServer) return json
            element.addProperty("webServer", rebased)
            element.toString()
        } catch (e: Exception) {
            json
        }
    }

    /**
     * Saves the name and moves every stored address from oldBase to newBase.
     * The database part runs on a worker thread; settings are committed so a later process restart keeps them.
     */
    fun save(name: String, oldBase: String, newBase: String) {
        SettingUtils.extraDeviceMark = name
        SettingUtils.callNoteUrl = rebaseUrl(SettingUtils.callNoteUrl, oldBase, newBase)
        SettingUtils.netAlertUrl = rebaseUrl(SettingUtils.netAlertUrl, oldBase, newBase)

        Thread {
            try {
                for (sender in Core.sender.getAllNonCache()) {
                    val updated = rebaseSenderSetting(sender.jsonSetting, oldBase, newBase)
                    if (updated != sender.jsonSetting) {
                        sender.jsonSetting = updated
                        Core.sender.update(sender)
                    }
                }
                for (rule in Core.rule.getAllNonCache()) {
                    var changed = false
                    for (sender in rule.senderList) {
                        val updated = rebaseSenderSetting(sender.jsonSetting, oldBase, newBase)
                        if (updated != sender.jsonSetting) {
                            sender.jsonSetting = updated
                            changed = true
                        }
                    }
                    if (changed) Core.rule.update(rule)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Rebasing addresses failed: ${e.message}", e)
            }
            SharedPreference.preference.edit().commit()
        }.start()
    }
}
