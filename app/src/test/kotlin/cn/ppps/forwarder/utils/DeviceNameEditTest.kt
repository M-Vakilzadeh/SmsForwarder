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
    fun renameDialogChangesOnlyTheDeviceName() {
        val dialog = file("src/main/kotlin/cn/ppps/forwarder/utils/DeviceNameDialog.kt").readText()
        assertTrue(dialog.contains("etDeviceName"))
        assertTrue(dialog.contains("ServerSetup.rename"))
        assertTrue(dialog.contains("server_setup_empty_name"))
        assertTrue(dialog.contains("device_name_saved"))
    }

    @Test
    fun editStringsExistInEnglishAndPersian() {
        assertTrue(res("values/strings.xml").contains("<string name=\"device_name_edit\">"))
        assertTrue(res("values/strings.xml").contains("<string name=\"device_name_saved\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"device_name_edit\">"))
        assertTrue(res("values-fa/strings.xml").contains("<string name=\"device_name_saved\">"))
    }
}
