package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DateRangeTest {

    @Test
    fun containsEveryDayInsideTheRange() {
        val range = DateRange(14050901, 14050923)
        assertTrue(range.contains(14050901))
        assertTrue(range.contains(14050910))
        assertTrue(range.contains(14050923))
        assertFalse(range.contains(14050831))
        assertFalse(range.contains(14050924))
    }

    @Test
    fun normalizesReversedEndpoints() {
        assertEquals(DateRange(14050901, 14050923), DateRange.of(14050923, 14050901))
        assertEquals(DateRange(14050923, 14050923), DateRange.of(14050923, 14050923))
    }

    @Test
    fun detectsASingleDay() {
        assertTrue(DateRange.of(14050923, 14050923).isSingleDay())
        assertFalse(DateRange.of(14050922, 14050923).isSingleDay())
    }

    @Test
    fun defaultsToToday() {
        val now = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
        }.timeInMillis
        assertEquals(DateRange(14050923, 14050923), DateRange.today(now))
    }

    @Test
    fun labelsSingleDaysAndRanges() {
        assertEquals("1405/09/22 - 1405/09/23", DateRange(14050922, 14050923).label())
        assertEquals("1405/09/23", DateRange(14050923, 14050923).label())
    }
}
