package cn.ppps.forwarder.entity

import cn.ppps.forwarder.R
import cn.ppps.forwarder.App
import cn.ppps.forwarder.utils.AppLocale
import java.io.Serializable

data class BatteryInfo(
    var level: String = "",
    var scale: String = "",
    var voltage: String = "",
    var temperature: String = "",
    var status: String = "",
    var health: String = "",
    var plugged: String = "",
) : Serializable {
    private fun payloadString(id: Int): String = AppLocale.englishContext(App.context).getString(id)

    override fun toString(): String {
        var msg = ""
        msg += "\n" + String.format(payloadString(R.string.battery_level), level)
        if (scale != "") msg += "\n" + String.format(payloadString(R.string.battery_scale), scale)
        if (voltage != "") msg += "\n" + String.format(payloadString(R.string.battery_voltage), voltage)
        if (temperature != "") msg += "\n" + String.format(payloadString(R.string.battery_temperature), temperature)
        msg += "\n" + String.format(payloadString(R.string.battery_status), status)
        msg += "\n" + String.format(payloadString(R.string.battery_health), health)
        msg += "\n" + String.format(payloadString(R.string.battery_plugged), plugged)
        return msg
    }
}
