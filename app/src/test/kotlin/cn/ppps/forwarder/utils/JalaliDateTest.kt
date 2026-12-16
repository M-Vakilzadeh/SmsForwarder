package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class JalaliDateTest {

    @Test
    fun convertsKnownGregorianDays() {
        assertEquals(Triple(1403, 1, 1), JalaliDate.toJalali(2024, 3, 20))
        assertEquals(Triple(1405, 9, 23), JalaliDate.toJalali(2026, 12, 14))
        assertEquals(Triple(1400, 1, 1), JalaliDate.toJalali(2021, 3, 21))
        assertEquals(Triple(1399, 12, 30), JalaliDate.toJalali(2021, 3, 20))
    }

    @Test
    fun roundTripsThroughGregorian() {
        val (jy, jm, jd) = JalaliDate.toJalali(2026, 12, 14)
        assertEquals(Triple(2026, 12, 14), JalaliDate.toGregorian(jy, jm, jd))
    }

    @Test
    fun buildsAndFormatsDateKeys() {
        val key = JalaliDate.key(1405, 9, 23)
        assertEquals(14050923, key)
        assertEquals("1405/09/23", JalaliDate.formatKey(key))
    }

    @Test
    fun addsAndSubtractsDaysAcrossMonthAndYearBoundaries() {
        assertEquals(14050701, JalaliDate.addDays(14050631, 1))
        assertEquals(14050930, JalaliDate.addDays(14051001, -1))
        assertEquals(14060101, JalaliDate.addDays(14051229, 1))
        assertEquals(14051229, JalaliDate.addDays(14060101, -1))
        assertEquals(14050921, JalaliDate.addDays(14050923, -2))
    }

    @Test
    fun formatsMillisInTheDeviceTimeZone() {
        val calendar = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 14, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("1405/09/23", JalaliDate.formatDate(calendar.timeInMillis))
        assertEquals("1405/09/23 14:05", JalaliDate.formatDateTime(calendar.timeInMillis))
        assertEquals(14050923, JalaliDate.key(calendar.timeInMillis))
    }
}
