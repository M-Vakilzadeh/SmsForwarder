package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JalaliMonthTest {

    @Test
    fun leapYearsFollowTheThirtyThreeYearCycle() {
        assertTrue(JalaliDate.isLeapYear(1399))
        assertTrue(JalaliDate.isLeapYear(1403))
        assertTrue(JalaliDate.isLeapYear(1408))
        assertFalse(JalaliDate.isLeapYear(1400))
        assertFalse(JalaliDate.isLeapYear(1404))
        assertFalse(JalaliDate.isLeapYear(1405))
    }

    @Test
    fun monthLengthsFollowThePersianCalendar() {
        for (month in 1..6) assertEquals(31, JalaliDate.monthLength(1405, month))
        for (month in 7..11) assertEquals(30, JalaliDate.monthLength(1405, month))
        assertEquals(29, JalaliDate.monthLength(1405, 12))
        assertEquals(30, JalaliDate.monthLength(1403, 12))
    }

    @Test
    fun splitsDateKeys() {
        val key = JalaliDate.key(1405, 9, 23)
        assertEquals(1405, JalaliDate.yearOf(key))
        assertEquals(9, JalaliDate.monthOf(key))
        assertEquals(23, JalaliDate.dayOf(key))
        assertEquals(1405, JalaliDate.yearOf(14050923))
    }

    @Test
    fun movesAcrossYearBoundaries() {
        assertEquals(1406 to 1, JalaliDate.addMonths(1405, 12, 1))
        assertEquals(1404 to 12, JalaliDate.addMonths(1405, 1, -1))
        assertEquals(1405 to 9, JalaliDate.addMonths(1405, 9, 0))
        assertEquals(1409 to 5, JalaliDate.addMonths(1405, 9, 44))
    }

    @Test
    fun firstWeekdayUsesSaturdayAsTheFirstColumn() {
        //1405/01/01 is 2026-03-21, a Saturday
        assertEquals(0, JalaliDate.weekdayOffset(JalaliDate.key(1405, 1, 1)))
        //1405/09/23 is 2026-12-14, a Monday
        assertEquals(2, JalaliDate.weekdayOffset(JalaliDate.key(1405, 9, 23)))
        //1405/09/25 is 2026-12-16, a Wednesday
        assertEquals(4, JalaliDate.weekdayOffset(JalaliDate.key(1405, 9, 25)))
    }
}
