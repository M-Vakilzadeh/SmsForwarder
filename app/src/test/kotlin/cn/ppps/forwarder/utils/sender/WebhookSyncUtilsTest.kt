package cn.ppps.forwarder.utils.sender

import cn.ppps.forwarder.entity.setting.WebhookSetting
import org.junit.Assert.assertEquals
import org.junit.Test

class WebhookSyncUtilsTest {

    @Test
    fun heartbeatUrl_usesConfiguredLoggerAlertUrl() {
        val setting = WebhookSetting(webServer = "https://n8n.example.ir/webhook-test/datasender")
        assertEquals(
            "https://n8n.example.ir/webhook/logger-alert",
            WebhookSyncUtils.heartbeatUrl(setting, " https://n8n.example.ir/webhook/logger-alert ")
        )
    }

    @Test
    fun heartbeatUrl_fallsBackToSiblingLoggerAlert() {
        assertEquals(
            "https://n8n.example.ir/webhook-test/logger-alert",
            WebhookSyncUtils.heartbeatUrl(WebhookSetting(webServer = "https://n8n.example.ir/webhook-test/datasender"), "")
        )
        assertEquals(
            "https://n8n.example.ir/webhook/logger-alert",
            WebhookSyncUtils.heartbeatUrl(WebhookSetting(webServer = "https://n8n.example.ir/webhook/datasender/"), "  ")
        )
    }
}
