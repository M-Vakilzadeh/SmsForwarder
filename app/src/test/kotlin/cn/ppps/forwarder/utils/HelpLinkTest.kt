package cn.ppps.forwarder.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HelpLinkTest {

    private val strings: File by lazy {
        listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
            .map { File(it) }
            .first { it.exists() }
    }

    @Test
    fun `help opens the repository simple mode help page`() {
        val xml = strings.readText()
        val match = Regex("<string name=\"url_help\">([^<]+)</string>").find(xml)
        assertTrue("url_help string not found", match != null)
        val url = match!!.groupValues[1]
        assertTrue(
            "url_help should point to M-Vakilzadeh/SmsForwarder help page, was: $url",
            url == "https://github.com/M-Vakilzadeh/SmsForwarder/blob/main/help/README.md",
        )
    }
}
