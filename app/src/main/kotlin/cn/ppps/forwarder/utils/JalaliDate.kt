package cn.ppps.forwarder.utils

import java.util.Calendar
import java.util.Locale

/**
 * Jalali (Persian) calendar helpers used by the simple call list.
 *
 * Pure conversion, no Android dependencies, so it can be unit tested. The device time zone decides
 * which Jalali day a timestamp belongs to.
 */
object JalaliDate {

    fun toJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val monthDays = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + monthDays[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        return if (days < 186) {
            Triple(jy, 1 + days / 31, 1 + days % 31)
        } else {
            Triple(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
        }
    }

    fun toGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        var jYear = jy + 1595
        var days = -355668 + 365 * jYear + (jYear / 33) * 8 + (jYear % 33 + 3) / 4 + jd +
                (if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * ((days - 1) / 36524)
            days = (days - 1) % 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val yearDays = intArrayOf(0, 31, if (isGregorianLeap(gy)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > yearDays[gm]) {
            gd -= yearDays[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun key(year: Int, month: Int, day: Int): Int = year * 10000 + month * 100 + day

    fun yearOf(key: Int): Int = key / 10000

    fun monthOf(key: Int): Int = key / 100 % 100

    fun dayOf(key: Int): Int = key % 100

    /** The first six months have 31 days, months 7-11 have 30 and Esfand has 29 or 30. */
    fun monthLength(year: Int, month: Int): Int = when {
        month <= 6 -> 31
        month <= 11 -> 30
        isLeapYear(year) -> 30
        else -> 29
    }

    /** The 33-year cycle used by [toJalali]: remainders 1, 5, 9, ... are leap years. */
    fun isLeapYear(year: Int): Boolean {
        val remainder = year % 33
        return remainder == 1 || remainder == 5 || remainder == 9 || remainder == 13 ||
                remainder == 17 || remainder == 22 || remainder == 26 || remainder == 30
    }

    /** Moves `delta` months from the given year/month, rolling the year over. */
    fun addMonths(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val total = year * 12 + (month - 1) + delta
        return total / 12 to total % 12 + 1
    }

    /** Moves `delta` days from the given date key, rolling months and years over. */
    fun addDays(key: Int, delta: Int): Int {
        val (gy, gm, gd) = toGregorian(yearOf(key), monthOf(key), dayOf(key))
        val calendar = Calendar.getInstance().apply {
            clear()
            set(gy, gm - 1, gd)
            add(Calendar.DAY_OF_MONTH, delta)
        }
        return key(calendar.timeInMillis)
    }

    /** Column of the day in a Saturday-first week: Saturday is 0 and Friday is 6. */
    fun weekdayOffset(key: Int): Int {
        val (gy, gm, gd) = toGregorian(yearOf(key), monthOf(key), dayOf(key))
        val calendar = Calendar.getInstance().apply {
            clear()
            set(gy, gm - 1, gd)
        }
        return calendar.get(Calendar.DAY_OF_WEEK) % 7
    }

    fun key(millis: Long): Int {
        val calendar = calendarOf(millis)
        val (year, month, day) = toJalali(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
        return key(year, month, day)
    }

    fun formatKey(key: Int): String = String.format(
        Locale.US, "%04d/%02d/%02d", key / 10000, key / 100 % 100, key % 100
    )

    fun formatDate(millis: Long): String = formatKey(key(millis))

    fun formatDateTime(millis: Long): String {
        val calendar = calendarOf(millis)
        return formatDate(millis) + String.format(
            Locale.US, " %02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE)
        )
    }

    fun time(millis: Long): String {
        val calendar = calendarOf(millis)
        return String.format(Locale.US, "%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
    }

    fun todayKey(millis: Long = System.currentTimeMillis()): Int = key(millis)

    private fun calendarOf(millis: Long): Calendar = Calendar.getInstance().apply { timeInMillis = millis }

    private fun isGregorianLeap(year: Int): Boolean =
        year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
}
