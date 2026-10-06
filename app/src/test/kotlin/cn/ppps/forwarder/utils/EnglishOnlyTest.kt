package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

//The app ships in English only: webhook payloads must never carry Chinese (or localized) labels
class EnglishOnlyTest {

    private val res: File by lazy {
        listOf("src/main/res", "app/src/main/res").map { File(it) }.first { it.isDirectory }
    }

    private val cjk = Regex("[\u4e00-\u9fff]")

    @Test
    fun noLocalizedValueFolders() {
        val localized = res.listFiles()!!.map { it.name }.filter { Regex("^values-(zh|en|fa)(-.*)?$").matches(it) }
        assertEquals(emptyList<String>(), localized)
    }

    @Test
    fun defaultValuesHaveNoChinese() {
        res.resolve("values").listFiles()!!.forEach { f ->
            val text = f.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            assertFalse(f.name, cjk.containsMatchIn(text))
        }
    }

    @Test
    fun callLabelsAreEnglish() {
        val strings = res.resolve("values/strings.xml").readText()
        assertTrue(strings.contains("<string name=\"contact\">Contact:</string>"))
        assertTrue(strings.contains("<string name=\"outgoing_call_ended\">Out Ended</string>"))
    }

    @Test
    fun appLocaleIsEnglish() {
        assertEquals("en", AppLocale.LOCALE.language)
        assertTrue(AppLocale.needsReset(Locale("fa")))
        assertTrue(AppLocale.needsReset(Locale.SIMPLIFIED_CHINESE))
        assertFalse(AppLocale.needsReset(Locale.ENGLISH))
        assertFalse(AppLocale.needsReset(Locale.US))
    }
}
