package cn.ppps.forwarder.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

//XUtil must be ready before SettingUtils class initialization, and the keep-alive implementation must be stable across Android versions
class AppStartupTest {

    private val moduleSource: File by lazy {
        val candidates = listOf("src/main/kotlin", "app/src/main/kotlin")
        File(candidates.first { File(it).isDirectory })
    }

    private val rootDir: File by lazy {
        if (File("app/build.gradle").isFile) File(".") else File("..")
    }

    private val appSource: String by lazy { File(moduleSource, "cn/ppps/forwarder/App.kt").readText() }

    private val appLocaleSource: String by lazy {
        File(moduleSource, "cn/ppps/forwarder/utils/AppLocale.kt").readText()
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

    //Cactus registers receivers without Android 13 export flags, so it crashes on new devices; the app owns its foreground service
    @Test
    fun brokenThirdPartyKeepAliveIsNotUsed() {
        assertFalse("Cactus dependency must be removed", File(rootDir, "app/build.gradle").readText().contains("com.gyf.cactus"))
        assertFalse("Cactus must not be started from App", appSource.contains("cactus {"))
        assertFalse("Cactus receiver must not be registered from App", appSource.contains("CactusReceiver"))
    }

    //LocaleList on Configuration exists from API 24 and Locale.forLanguageTag from API 21; the app supports API 19
    @Test
    fun localeLookupUsesCompatApiForOlderAndroidVersions() {
        assertFalse(appLocaleSource.contains("configuration?.locales"))
        assertFalse(appLocaleSource.contains("configuration.locales"))
        assertFalse(appLocaleSource.contains("Locale.forLanguageTag"))
        assertTrue(appLocaleSource.contains("ConfigurationCompat.getLocales"))
    }

    @Test
    fun receiverRegistrationUsesAndroid13ExportFlags() {
        assertTrue(appSource.contains("ContextCompat.registerReceiver"))
    }
}
