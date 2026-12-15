package cn.ppps.forwarder.entity

import android.util.Patterns
import com.google.gson.annotations.SerializedName
import cn.ppps.forwarder.R
import cn.ppps.forwarder.App
import cn.ppps.forwarder.utils.AppLocale
import java.io.Serializable
import java.util.*

data class ContactInfo(
    val name: String = "",
    @SerializedName("phone_number")
    val phoneNumber: String = "",
) : Serializable {
    private fun payloadString(id: Int): String = AppLocale.englishContext(App.context).getString(id)


    val firstLetter: String
        get() {
            return if (name.matches(Patterns.PHONE.toRegex())) "#" else name[0].toString().uppercase(Locale.getDefault())
        }

    override fun toString(): String {
        return String.format(payloadString(R.string.contact_info), name, phoneNumber)
    }
}