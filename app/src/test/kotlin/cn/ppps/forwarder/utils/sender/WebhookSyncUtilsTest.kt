package cn.ppps.forwarder.utils.sender

import cn.ppps.forwarder.entity.setting.WebhookSetting
import cn.ppps.forwarder.utils.DefaultConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class WebhookSyncUtilsTest {

    @Test
    fun selectsTheWebhookSenderReferencedByTheActiveRule() {
        val template = listOf("src/main/assets/default_config.json", "app/src/main/assets/default_config.json")
            .map { File(it) }.first { it.exists() }.readText()
        val info = DefaultConfig.parse(DefaultConfig.applyBaseUrl(template, "https://example.org"))
        val setting = WebhookSyncUtils.selectWebhookSetting(info.senderList!!, info.ruleList!!)
        assertEquals("https://example.org/webhook/datasender", setting?.webServer)
    }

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
