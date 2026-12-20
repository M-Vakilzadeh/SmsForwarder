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

    //Trims the name, normalizes Arabic yeh/kaf and rejects anything but Persian letters, spaces and ZWNJ
    fun validName(raw: String): String? {
        val normalized = raw.trim()
            .replace('\u064A', '\u06CC')
            .replace('\u0643', '\u06A9')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isEmpty()) return null
        var letters = 0
        for (ch in normalized) {
            when {
                ch == ' ' || ch == '\u200C' -> Unit
                ch.code in 0x0600..0x06FF && ch.isLetter() -> letters++
                else -> return null
            }
        }
        return if (letters >= 2) normalized else null
    }

    //Returns the new normalized name, or the current name when the input is not a valid Persian name
    fun renamed(raw: String, current: String): String = validName(raw) ?: current

    //Normalizes an Iranian mobile number to 09xxxxxxxxx; returns null when it is not a valid mobile number
    fun validPhone(raw: String): String? {
        var digits = DigitsUtils.toAsciiDigits(raw).filter { it.isDigit() }
        if (digits.startsWith("0098") && digits.length >= 14) digits = digits.substring(4)
        else if (digits.startsWith("98") && digits.length >= 12) digits = digits.substring(2)
        if (digits.length == 10 && digits.startsWith("9")) digits = "0$digits"
        return digits.takeIf { Regex("^09\\d{9}$").matches(it) }
    }

    //Changes only the Persian name and phone number; server addresses stay untouched
    fun rename(rawName: String, rawPhone: String): Boolean {
        val name = validName(rawName) ?: return false
        val phone = validPhone(rawPhone) ?: return false
        SettingUtils.extraDeviceMark = name
        SettingUtils.expertPhone = phone
        Thread { SharedPreference.preference.edit().commit() }.start()
        return true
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
    fun save(name: String, phone: String, oldBase: String, newBase: String) {
        SettingUtils.extraDeviceMark = name
        SettingUtils.expertPhone = phone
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
