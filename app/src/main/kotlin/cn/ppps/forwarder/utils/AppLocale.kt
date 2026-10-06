package cn.ppps.forwarder.utils

import java.util.Locale

//The app is English-only, regardless of the phone's system language (labels and digits in payloads stay parseable)
object AppLocale {
    val LOCALE: Locale = Locale.ENGLISH

    fun needsReset(current: Locale): Boolean = current.language != LOCALE.language
}
