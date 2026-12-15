package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationTest {

    private val res: File by lazy {
        listOf("src/main/res", "app/src/main/res").map { File(it) }.first { it.isDirectory }
    }

    private val placeholder = Regex("%(?:\\d+\\$)?[a-zA-Z%]")

    private fun strings(file: File): Map<String, Pair<String, Boolean>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = linkedMapOf<String, Pair<String, Boolean>>()
        for (i in 0 until nodes.length) {
            val e = nodes.item(i) as Element
            val name = e.getAttribute("name")
            val translatable = e.getAttribute("translatable") != "false"
            result[name] = (e.textContent ?: "") to translatable
        }
        return result
    }

    @Test
    fun persianAndEnglishKeysMatchExactly() {
        val source = strings(res.resolve("values/strings.xml"))
        val persian = strings(res.resolve("values-fa/strings.xml"))
        val required = source.filterValues { it.second }.keys
        assertEquals(emptySet<String>(), required - persian.keys)
        assertEquals(emptySet<String>(), persian.keys - required)
    }

    @Test
    fun placeholdersMatchForEveryTranslatedString() {
        val source = strings(res.resolve("values/strings.xml"))
        val persian = strings(res.resolve("values-fa/strings.xml"))
        persian.forEach { (key, value) ->
            val english = source.getValue(key).first
            assertEquals(
                "$key placeholders differ",
                placeholder.findAll(english).map { it.value }.sorted().toList(),
                placeholder.findAll(value.first).map { it.value }.sorted().toList()
            )
            assertFalse("$key has empty translation", value.first.isBlank())
        }
    }

    @Test
    fun criticalTechnicalKeysAreNotTranslatable() {
        val source = strings(res.resolve("values/strings.xml"))
        listOf(
            "tag_from", "tag_sms", "tag_receive_time",
            "CONJUNCTION_AND", "FILED_PHONE_NUM", "SURE_YES", "CHECK_CONTAIN",
            "regex_multi_match", "phone_numbers_regex", "phone_numbers_with_tag_regex",
            "msg_content_regex", "wol_port_regex", "bark_server_regex",
            "pushplus_plus", "pushplus_hxtrip", "other_mail_type",
            "post", "get", "put", "patch", "udp", "tcp", "mqtt", "ssl",
            "app_name",
        ).forEach { key ->
            assertFalse("$key must stay untranslated", source.getValue(key).second)
        }
    }

    @Test
    fun persianUsesPersianFontAndSupportsRtl() {
        assertTrue(res.resolve("values-fa/styles.xml").readText().contains("@font/vazirmatn"))
        val manifest = res.resolve("../AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:supportsRtl=\"true\""))
        assertTrue(manifest.contains("android:localeConfig=\"@xml/locales_config\""))
        assertTrue(manifest.contains("AppLocalesMetadataHolderService"))
    }
}
