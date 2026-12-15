package cn.ppps.forwarder.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NotificationVibrationTest {

    @Test
    fun vibrationIsOffByDefault() {
        assertFalse(DEFAULT_NOTIFICATION_VIBRATION)
    }

    @Test
    fun settingsIconDialogExposesVibrationToggle() {
        val dialog = listOf(
            File("src/main/kotlin/cn/ppps/forwarder/utils/AccessSetupDialog.kt"),
            File("app/src/main/kotlin/cn/ppps/forwarder/utils/AccessSetupDialog.kt"),
        ).first { it.exists() }.readText()
        assertTrue(dialog.contains("notification_vibration"))
        assertTrue(dialog.contains("enableNotificationVibration"))
        assertTrue(dialog.contains("ForegroundNotificationChannel.ensure"))
    }
}
