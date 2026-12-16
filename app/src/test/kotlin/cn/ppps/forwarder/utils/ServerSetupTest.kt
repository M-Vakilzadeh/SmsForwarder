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
    fun validName_trimsAndRejectsBlankNames() {
        assertEquals("Reception", ServerSetup.validName("  Reception  "))
        assertNull(ServerSetup.validName("   "))
    }

    @Test
    fun renameOnlyChangesTheDeviceName() {
        assertEquals("Reception", ServerSetup.renamed("  Reception  ", "Old"))
        assertEquals("Old", ServerSetup.renamed("   ", "Old"))
    }

    @Test
    fun rebaseSenderSetting_leavesOtherServersAndInvalidJsonAlone() {
        val other = """{"webServer":"https://other.example.ir/hook"}"""
        assertEquals(other, ServerSetup.rebaseSenderSetting(other, "https://old.example.ir", "https://new.example.ir"))
        assertEquals("not json", ServerSetup.rebaseSenderSetting("not json", "https://old.example.ir", "https://new.example.ir"))
        assertEquals("{}", ServerSetup.rebaseSenderSetting("{}", "https://old.example.ir", "https://new.example.ir"))
    }
}
