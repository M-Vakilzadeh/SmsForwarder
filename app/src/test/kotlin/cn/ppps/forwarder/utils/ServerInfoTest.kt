package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerInfoTest {

    @Test
    fun baseUrlIsDerivedFromTheStoredWebhookAddresses() {
        assertEquals("https://n8n.example.ir", ServerInfo.baseUrl("https://n8n.example.ir/webhook/call-note", ""))
        assertEquals("https://example.com/base", ServerInfo.baseUrl("", "https://example.com/base/webhook/logger-alert"))
        assertEquals("https://example.com", ServerInfo.baseUrl("https://example.com/webhook/call-note", "https://example.com/webhook/logger-alert"))
    }

    @Test
    fun emptyUrlsProduceAnEmptyBaseUrl() {
        assertEquals("", ServerInfo.baseUrl("", ""))
        assertEquals("", ServerInfo.baseUrl("   ", "  "))
    }

    @Test
    fun deviceNameFallsBackWhenBlank() {
        assertEquals("Reception phone", ServerInfo.deviceName("Reception phone"))
        assertEquals("Unknown device", ServerInfo.deviceName("   "))
    }
}
