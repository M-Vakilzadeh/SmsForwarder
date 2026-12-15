package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DrawerMenuTest {

    @Test
    fun `expert layout has one slot per row including the spaces`() {
        val layout = DrawerMenu.layout(simpleMode = false)
        assertEquals(16, layout.size)
        assertEquals(DrawerMenu.NONE, layout[4])
        assertEquals(DrawerMenu.NONE, layout[10])
        assertEquals(DrawerMenu.NONE, layout[13])
    }

    @Test
    fun `every expert action sits at its own row`() {
        val layout = DrawerMenu.layout(simpleMode = false)
        assertEquals(DrawerMenu.LOGS, layout[0])
        assertEquals(DrawerMenu.RULES, layout[1])
        assertEquals(DrawerMenu.SENDERS, layout[2])
        assertEquals(DrawerMenu.SETTINGS, layout[3])
        assertEquals(DrawerMenu.TASKS, layout[5])
        assertEquals(DrawerMenu.SERVER, layout[6])
        assertEquals(DrawerMenu.CLIENT, layout[7])
        assertEquals(DrawerMenu.FRPC, layout[8])
        assertEquals(DrawerMenu.APPS, layout[9])
        assertEquals(DrawerMenu.HELP, layout[11])
        assertEquals(DrawerMenu.ABOUT, layout[12])
        assertEquals(DrawerMenu.MODE, layout[14])
        assertEquals(DrawerMenu.LANGUAGE, layout[15])
    }

    /** Regression: rows after a space used to run the action of a different row, so "Simple mode" did nothing. */
    @Test
    fun `about does not switch the mode in expert layout`() {
        val layout = DrawerMenu.layout(simpleMode = false)
        assertNotEquals(DrawerMenu.MODE, layout[12])
        assertEquals(DrawerMenu.MODE, layout[14])
    }

    @Test
    fun `simple layout shows only the mode switch and help`() {
        assertEquals(
            listOf(DrawerMenu.MODE, DrawerMenu.NONE, DrawerMenu.HELP, DrawerMenu.ABOUT, DrawerMenu.LANGUAGE),
            DrawerMenu.layout(simpleMode = true),
        )
    }

    @Test
    fun `tab rows keep their own index`() {
        val layout = DrawerMenu.layout(simpleMode = false)
        listOf(DrawerMenu.LOGS, DrawerMenu.RULES, DrawerMenu.SENDERS, DrawerMenu.SETTINGS).forEachIndexed { index, id ->
            assertEquals(index, id)
            assertEquals(id, layout[index])
        }
    }

    @Test
    fun `space rows and unknown positions have no action`() {
        assertEquals(DrawerMenu.NONE, DrawerMenu.actionAt(simpleMode = false, position = 10))
        assertEquals(DrawerMenu.NONE, DrawerMenu.actionAt(simpleMode = true, position = 1))
        assertEquals(DrawerMenu.NONE, DrawerMenu.actionAt(simpleMode = true, position = 7))
        assertEquals(DrawerMenu.MODE, DrawerMenu.actionAt(simpleMode = true, position = 0))
        assertEquals(DrawerMenu.MODE, DrawerMenu.actionAt(simpleMode = false, position = 14))
    }
}
