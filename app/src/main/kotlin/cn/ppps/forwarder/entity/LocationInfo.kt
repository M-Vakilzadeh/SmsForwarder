package cn.ppps.forwarder.entity

import cn.ppps.forwarder.R
import cn.ppps.forwarder.App
import cn.ppps.forwarder.utils.AppLocale
import java.io.Serializable

data class LocationInfo(
    var longitude: Double = 0.0,
    var latitude: Double = 0.0,
    var address: String = "",
    var time: String = "",
    var provider: String = ""
) : Serializable {
    private fun payloadString(id: Int): String = AppLocale.englishContext(App.context).getString(id)


    override fun toString(): String {
        var msg = ""
        msg += "\n" + String.format(payloadString(R.string.location_longitude), longitude)
        msg += "\n" + String.format(payloadString(R.string.location_latitude), latitude)
        if (address != "") msg += "\n" + String.format(payloadString(R.string.location_address), address)
        if (time != "") msg += "\n" + String.format(payloadString(R.string.location_time), time)
        if (provider != "") msg += "\n" + String.format(payloadString(R.string.location_provider), provider)
        return msg + "\n"
    }

}
