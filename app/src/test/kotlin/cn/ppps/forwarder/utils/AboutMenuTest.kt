package cn.ppps.forwarder.utils

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class AboutMenuTest {

    private fun layout(): String =
        listOf(
            File("src/main/res/layout/fragment_about.xml"),
            File("app/src/main/res/layout/fragment_about.xml"),
        ).first { it.exists() }.readText()

    @Test
    fun `about menu hides removed items`() {
        val layout = layout()
        listOf(
            "menu_join_preview_program",
            "menu_wechat_miniprogram",
            "menu_donation",
            "about_item_open_source",
            "btn_github",
            "btn_gitee",
        ).forEach { id ->
            assertFalse("fragment_about.xml still contains $id", layout.contains(id))
        }
    }
}
