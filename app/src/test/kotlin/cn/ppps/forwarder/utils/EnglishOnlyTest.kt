package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

//Default strings stay English; Persian lives in values-fa and no Chinese locale is shipped
class EnglishOnlyTest {

    private val res: File by lazy {
        listOf("src/main/res", "app/src/main/res").map { File(it) }.first { it.isDirectory }
    }

    private val cjk = Regex("[\u4e00-\u9fff]")

    @Test
    fun noChineseLocalizedValueFolders() {
        val localized = res.listFiles()!!.map { it.name }.filter { Regex("^values-(zh|en)(-.*)?$").matches(it) }
        assertEquals(emptyList<String>(), localized)
        assertTrue(File(res, "values-fa/strings.xml").exists())
    }

    @Test
    fun defaultValuesHaveNoChinese() {
        res.resolve("values").listFiles()!!.forEach { f ->
            val text = f.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            assertFalse(f.name, cjk.containsMatchIn(text))
        }
    }

    @Test
    fun persianValuesHaveNoChinese() {
        val text = res.resolve("values-fa/strings.xml").readText()
            .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        assertFalse(cjk.containsMatchIn(text))
    }

    @Test
    fun callLabelsAreEnglish() {
        val strings = res.resolve("values/strings.xml").readText()
        assertTrue(strings.contains("<string name=\"contact\">Contact:</string>"))
        assertTrue(strings.contains("<string name=\"outgoing_call_ended\">Out Ended</string>"))
    }

    @Test
    fun appLocaleNormalizesSupportedLanguages() {
        assertEquals(AppLocale.TAG_PERSIAN, AppLocale.normalizeTag("fa-IR"))
        assertEquals(AppLocale.TAG_ENGLISH, AppLocale.normalizeTag("en_US"))
        assertEquals(AppLocale.TAG_SYSTEM, AppLocale.normalizeTag(""))
        assertEquals(AppLocale.TAG_SYSTEM, AppLocale.normalizeTag("de"))
        assertEquals("en", AppLocale.PAYLOAD_LOCALE.language)
        assertEquals(Locale.ENGLISH, AppLocale.PAYLOAD_LOCALE)
    }
}
