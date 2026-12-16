package cn.ppps.forwarder.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

//XUtil must be ready before SettingUtils class initialization, and the Cactus remote process must not boot the whole app
class AppStartupTest {

    private val appSource: String by lazy {
        val candidates = listOf("src/main/kotlin", "app/src/main/kotlin")
        val root = candidates.map { File(it) }.first { it.isDirectory }
        File(root, "cn/ppps/forwarder/App.kt").readText()
    }

    @Test
    fun baseLibrariesInitializeBeforeSettingUtilsIsTouched() {
        val libsInit = appSource.indexOf("XBasicLibInit.init(this)")
        val settingsRead = appSource.indexOf("SettingUtils.lastVersionCode")
        assertTrue("XBasicLibInit.init(this) is missing", libsInit >= 0)
        assertTrue("SettingUtils.lastVersionCode is missing", settingsRead >= 0)
        assertTrue("XBasicLibInit.init(this) must run before SettingUtils is accessed", libsInit < settingsRead)
    }

    @Test
    fun remoteKeepAliveProcessSkipsMainAppInitialization() {
        assertTrue(appSource.contains("if (!isMainProcess()) return"))
        assertTrue(appSource.contains("private fun isMainProcess(): Boolean"))
    }
}
