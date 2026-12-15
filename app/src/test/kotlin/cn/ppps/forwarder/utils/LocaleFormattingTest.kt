package cn.ppps.forwarder.utils

import cn.ppps.forwarder.utils.sender.WebhookUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class LocaleFormattingTest {

    @Test
    fun payloadDateFormattingStaysAsciiEnglish() {
        val previousLocale = Locale.getDefault()
        val previousZone = TimeZone.getDefault()
        try {
            //The app pins default formatting to English even when the UI language is Persian
            Locale.setDefault(AppLocale.PAYLOAD_LOCALE)
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val date = Date(1_797_336_000_000L) // 2026-12-15 12:00:00 UTC
            assertEquals("2026-12-15 12:00:00", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(date))
            assertEquals("2026-12-15 12:00:00", SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date))
            assertEquals(
                "2026-12-15 12:00:00",
                WebhookUtils.formatDateTime(date, "yyyy-MM-dd HH:mm:ss")
            )
        } finally {
            Locale.setDefault(previousLocale)
            TimeZone.setDefault(previousZone)
        }
    }

    @Test
    fun payloadNumbersNeverUsePersianDigits() {
        val text = String.format(AppLocale.PAYLOAD_LOCALE, "%d-%02d", 1234, 5)
        assertEquals("1234-05", text)
    }
}
