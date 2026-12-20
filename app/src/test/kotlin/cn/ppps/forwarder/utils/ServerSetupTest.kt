package cn.ppps.forwarder.utils

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerSetupTest {

    @Test
    fun rebaseUrl_movesAddressesThatSitUnderTheOldBase() {
        assertEquals(
            "https://new.example.ir/webhook/call-note",
            ServerSetup.rebaseUrl("https://old.example.ir/webhook/call-note", "https://old.example.ir", "https://new.example.ir")
        )
        assertEquals(
            "https://new.example.ir/base/webhook/logger-alert?x=1",
            ServerSetup.rebaseUrl("https://old.example.ir/base/webhook/logger-alert?x=1", "https://old.example.ir/base", "https://new.example.ir/base")
        )
    }

    @Test
    fun rebaseUrl_keepsAddressesOnOtherHostsAndEmptyValues() {
        assertEquals(
            "https://other.example.ir/webhook/x",
            ServerSetup.rebaseUrl("https://other.example.ir/webhook/x", "https://old.example.ir", "https://new.example.ir")
        )
        assertEquals("", ServerSetup.rebaseUrl("", "https://old.example.ir", "https://new.example.ir"))
        assertEquals(
            "https://old.example.ir/webhook/x",
            ServerSetup.rebaseUrl("https://old.example.ir/webhook/x", "", "https://new.example.ir")
        )
    }

    @Test
    fun rebaseSenderSetting_rewritesOnlyTheWebServer() {
        val json = """{"method":"POST","webServer":"https://old.example.ir/webhook/datasender","secret":"keep"}"""
        val out = ServerSetup.rebaseSenderSetting(json, "https://old.example.ir", "https://new.example.ir")
        val obj = JsonParser.parseString(out).asJsonObject
        assertEquals("https://new.example.ir/webhook/datasender", obj.get("webServer").asString)
        assertEquals("POST", obj.get("method").asString)
        assertEquals("keep", obj.get("secret").asString)
    }

    @Test
    fun validName_requiresPersianLettersAndNormalizesArabicVariants() {
        assertEquals("علی رضایی", ServerSetup.validName("  علی   رضایی  "))
        assertEquals("علی کریمی", ServerSetup.validName("علي كريمي"))
        assertEquals("زهرا\u200Cسادات", ServerSetup.validName("زهرا\u200Cسادات"))
    }

    @Test
    fun validName_rejectsLatinDigitsEmojiAndBlankNames() {
        assertNull(ServerSetup.validName("   "))
        assertNull(ServerSetup.validName("Reception"))
        assertNull(ServerSetup.validName("Ali رضایی"))
        assertNull(ServerSetup.validName("علی 123"))
        assertNull(ServerSetup.validName("میترا شفیعی ☘️"))
        assertNull(ServerSetup.validName("۱۲۳۴"))
    }

    @Test
    fun validPhone_normalizesIranianMobileNumbers() {
        assertEquals("09123456789", ServerSetup.validPhone("0912 345 6789"))
        assertEquals("09123456789", ServerSetup.validPhone("+98 912 345 6789"))
        assertEquals("09123456789", ServerSetup.validPhone("00989123456789"))
        assertEquals("09123456789", ServerSetup.validPhone("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("09123456789", ServerSetup.validPhone("9123456789"))
    }

    @Test
    fun validPhone_rejectsInvalidNumbers() {
        assertNull(ServerSetup.validPhone(""))
        assertNull(ServerSetup.validPhone("12345"))
        assertNull(ServerSetup.validPhone("08123456789"))
        assertNull(ServerSetup.validPhone("0912345678"))
        assertNull(ServerSetup.validPhone("0912abc6789"))
    }

    @Test
    fun renameOnlyChangesTheDeviceNameAndPhone() {
        assertEquals("علی رضایی", ServerSetup.renamed("  علی رضایی  ", "قدیمی"))
        assertEquals("قدیمی", ServerSetup.renamed("Ali", "قدیمی"))
    }

    @Test
    fun rebaseSenderSetting_leavesOtherServersAndInvalidJsonAlone() {
        val other = """{"webServer":"https://other.example.ir/hook"}"""
        assertEquals(other, ServerSetup.rebaseSenderSetting(other, "https://old.example.ir", "https://new.example.ir"))
        assertEquals("not json", ServerSetup.rebaseSenderSetting("not json", "https://old.example.ir", "https://new.example.ir"))
        assertEquals("{}", ServerSetup.rebaseSenderSetting("{}", "https://old.example.ir", "https://new.example.ir"))
    }
}
