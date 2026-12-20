package cn.ppps.forwarder.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

//The device name shown in the simple header is the closest place to edit it
class DeviceNameEditTest {

    private val root: File by lazy {
        listOf(".", "..").map { File(it) }.first {
            File(it, "app/src/main/res/values/strings.xml").isFile ||
                File(it, "src/main/res/values/strings.xml").isFile
        }
    }

    private fun file(path: String): File =
        listOf(File(root, "app/$path"), File(root, path)).first { it.isFile }

    private fun res(path: String): String = file("src/main/res/$path").readText()

    @Test
    fun headerHasAnAccessibleEditButtonNextToTheDeviceName() {
        val layout = res("layout/fragment_simple.xml")
        assertTrue(layout.contains("android:id=\"@+id/tv_user\""))
        assertTrue(layout.contains("android:id=\"@+id/btn_edit_device_name\""))
        assertTrue(layout.contains("android:contentDescription=\"@string/device_name_edit\""))
    }

    @Test
    fun simpleFragmentOpensTheRenameDialogAndRefreshesTheHeader() {
        val source = file("src/main/kotlin/cn/ppps/forwarder/fragment/SimpleFragment.kt").readText()
        assertTrue(source.contains("btnEditDeviceName.setOnClickListener"))
        assertTrue(source.contains("DeviceNameDialog.show(requireActivity())"))
    }

    @Test
    fun renameDialogRequiresPersianNameAndPhone() {
        val dialog = file("src/main/kotlin/cn/ppps/forwarder/utils/DeviceNameDialog.kt").readText()
        assertTrue(dialog.contains("etDeviceName"))
        assertTrue(dialog.contains("etExpertPhone"))
        assertTrue(dialog.contains("ServerSetup.validName"))
        assertTrue(dialog.contains("ServerSetup.validPhone"))
        assertTrue(dialog.contains("name_must_be_persian"))
        assertTrue(dialog.contains("invalid_phone_number"))
        assertTrue(dialog.contains("ServerSetup.rename"))
        assertTrue(dialog.contains("device_name_saved"))
    }

    @Test
    fun dialogsHavePhoneField() {
        assertTrue(res("layout/dialog_device_name.xml").contains("android:id=\"@+id/et_expert_phone\""))
        assertTrue(res("layout/dialog_server_setup.xml").contains("android:id=\"@+id/et_expert_phone\""))
    }

    @Test
    fun simpleScreenForcesProfileBeforeUseWhenInvalid() {
        val source = file("src/main/kotlin/cn/ppps/forwarder/fragment/SimpleFragment.kt").readText()
        assertTrue(source.contains("ServerSetup.validName"))
        assertTrue(source.contains("ServerSetup.validPhone"))
        assertTrue(source.contains("required = true"))
        val heartbeat = file("src/main/kotlin/cn/ppps/forwarder/workers/HeartbeatReporter.kt").readText()
        assertTrue(heartbeat.contains("\"expert_phone\""))
        val msgInfo = file("src/main/kotlin/cn/ppps/forwarder/entity/MsgInfo.kt").readText()
        assertTrue(msgInfo.contains("tag_phone_number"))
    }

    @Test
    fun editStringsExistInEnglishAndPersian() {
        assertTrue(res("values/strings.xml").contains("<string name=\"device_name_edit\">"))
        assertTrue(res("values/strings.xml").contains("<string name=\"device_name_saved\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"device_name_edit\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"device_name_saved\">"))
        assertTrue(res("values/strings.xml").contains("<string name=\"name_must_be_persian\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"name_must_be_persian\">"))
        assertTrue(res("values/strings.xml").contains("<string name=\"invalid_phone_number\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"invalid_phone_number\">"))
    }
}
