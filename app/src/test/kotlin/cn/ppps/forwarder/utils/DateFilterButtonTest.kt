package cn.ppps.forwarder.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

//The date filter button must read as a clickable control and show when a filter is active
class DateFilterButtonTest {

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
    fun filteredLabelMakesTheActiveFilterExplicit() {
        val strings = res("values/strings.xml")
        assertTrue(strings.contains("<string name=\"simple_filter_range\">Filtered: %1\$s</string>"))
    }

    @Test
    fun buttonHasChipBackgroundIconAndSelectedAppearance() {
        val layout = res("layout/fragment_simple.xml")
        assertTrue(layout.contains("android:id=\"@+id/btn_filter\""))
        assertTrue(layout.contains("android:background=\"@drawable/bg_date_filter\""))
        assertTrue(layout.contains("android:drawableStart=\"@drawable/ic_calendar\""))
        assertTrue(layout.contains("android:textColor=\"@color/date_filter_text\""))
        assertTrue(layout.contains("android:clickable=\"true\""))

        val background = res("drawable/bg_date_filter.xml")
        assertTrue(background.contains("android:state_selected=\"true\""))
        assertTrue(background.contains("android:state_pressed=\"true\""))
        assertTrue(background.contains("<stroke"))

        val textColor = res("color/date_filter_text.xml")
        assertTrue(textColor.contains("android:state_selected=\"true\""))
    }

    @Test
    fun fragmentMarksTheButtonSelectedOnlyWhenFiltered() {
        val source = file("src/main/kotlin/cn/ppps/forwarder/fragment/SimpleFragment.kt").readText()
        assertTrue(source.contains("btnFilter.isSelected = range != null"))
    }
}
