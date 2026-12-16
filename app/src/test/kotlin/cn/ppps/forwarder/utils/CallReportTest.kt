package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CallReportTest {

    private val todayKey = JalaliDate.key(1405, 9, 23) // Monday 1405/09/23, week starts Saturday 1405/09/21

    private fun millis(jy: Int, jm: Int, jd: Int, hour: Int = 12): Long {
        val (gy, gm, gd) = JalaliDate.toGregorian(jy, jm, jd)
        return Calendar.getInstance().apply {
            clear()
            set(gy, gm - 1, gd, hour, 0, 0)
        }.timeInMillis
    }

    private fun call(
        name: String = "",
        number: String = "09120000001",
        jy: Int = 1405,
        jm: Int = 9,
        jd: Int = 23,
        hour: Int = 12,
        type: Int = 1,
        duration: Int = 0,
    ): CallInfo = CallInfo(
        name = name,
        number = number,
        dateLong = millis(jy, jm, jd, hour),
        duration = duration,
        type = type,
    )

    @Test
    fun countsCallsForTodayThisWeekAndThisMonth() {
        val calls = listOf(
            call(jd = 23),
            call(jd = 23),
            call(jd = 21),
            call(jd = 15),
            call(jm = 8, jd = 20),
        )

        val data = CallReport.build(calls, todayKey)

        assertEquals(2, data.stats.getValue(ReportPeriod.DAY).total)
        assertEquals(3, data.stats.getValue(ReportPeriod.WEEK).total)
        assertEquals(4, data.stats.getValue(ReportPeriod.MONTH).total)
    }

    @Test
    fun weekCountsDaysFromThePreviousMonthWhenTheWeekOverlaps() {
        val firstOfNextMonth = JalaliDate.key(1405, 10, 2)
        val calls = listOf(
            call(jm = 9, jd = 28),
            call(jm = 10, jd = 1),
            call(jm = 10, jd = 2),
            call(jm = 10, jd = 2),
        )

        val data = CallReport.build(calls, firstOfNextMonth)

        // Week starts Saturday 1405/09/28 and ends 1405/10/04
        assertEquals(2, data.stats.getValue(ReportPeriod.DAY).total)
        assertEquals(4, data.stats.getValue(ReportPeriod.WEEK).total)
        assertEquals(3, data.stats.getValue(ReportPeriod.MONTH).total)
    }

    @Test
    fun splitsCallTypesDurationAndUniqueContacts() {
        val calls = listOf(
            call(number = "09120000001", jd = 23, type = 1, duration = 30),
            call(name = "Ali", number = "09120000002", jd = 23, type = 2, duration = 90),
            call(name = "Ali", number = "09120000002", jd = 23, type = 3, duration = 0),
            call(number = "09120000001", jm = 8, jd = 20, type = 1, duration = 10),
        )

        val day = CallReport.build(calls, todayKey).stats.getValue(ReportPeriod.DAY)

        assertEquals(3, day.total)
        assertEquals(1, day.incoming)
        assertEquals(1, day.outgoing)
        assertEquals(1, day.missed)
        assertEquals(120, day.totalDurationSeconds)
        assertEquals(2, day.uniqueContacts)
        assertEquals(12, day.busiestHour)
        assertEquals(2, day.busiestWeekday)
    }

    @Test
    fun groupsContactsWithCountsInAllPeriods() {
        val calls = listOf(
            call(name = "Ali", number = "09120000001", jd = 23),
            call(name = "Ali", number = "09120000001", jd = 23),
            call(name = "Ali", number = "09120000001", jd = 21),
            call(name = "Ali", number = "09120000001", jd = 15),
            call(name = "Ali", number = "09120000001", jm = 8, jd = 20),
            call(name = "Sara", number = "09120000002", jd = 23, duration = 40),
        )

        val contacts = CallReport.build(calls, todayKey).contacts
        val ali = contacts.first { it.number == "09120000001" }

        assertEquals("Ali", ali.name)
        assertEquals(2, ali.dayCount)
        assertEquals(3, ali.weekCount)
        assertEquals(4, ali.monthCount)
        assertEquals(4, ali.count(ReportPeriod.MONTH))
    }

    @Test
    fun contactsWithoutNameUseNumberAndUnknownCallsStillGroup() {
        val calls = listOf(
            call(name = "", number = "09120000009", jd = 23),
            call(name = "", number = "", jd = 23),
        )

        val contacts = CallReport.build(calls, todayKey).contacts

        assertEquals(2, contacts.size)
        assertTrue(contacts.any { it.number == "09120000009" && it.name == "" })
        assertNotNull(contacts.firstOrNull { it.number == "" && it.name == "" })
    }

    @Test
    fun buildsDailyWeeklyAndMonthlyTrends() {
        val calls = listOf(
            call(jd = 23, hour = 9),
            call(jd = 23, hour = 14),
            call(jd = 22, hour = 10),
            call(jd = 21, hour = 11),
            call(jd = 15, hour = 11),
            call(jm = 8, jd = 20),
            call(jm = 4, jd = 10),
        )

        val data = CallReport.build(calls, todayKey)

        assertEquals(14, data.dailyTrend.size)
        assertEquals(2, data.dailyTrend.last().value)
        assertEquals(1, data.dailyTrend[data.dailyTrend.size - 2].value)
        assertEquals(1, data.dailyTrend.first { it.label == "09/21" }.value)

        assertEquals(8, data.weeklyTrend.size)
        assertEquals(4, data.weeklyTrend.last().value)
        assertEquals(1, data.weeklyTrend[data.weeklyTrend.size - 2].value)

        assertEquals(6, data.monthlyTrend.size)
        assertEquals(5, data.monthlyTrend.last().value)
        assertEquals(1, data.monthlyTrend[4].value)
        assertEquals(1, data.monthlyTrend[0].value)
    }

    @Test
    fun buildsWeekdayAndHourDistributionsForTheLastThirtyDays() {
        val calls = listOf(
            call(jd = 23, hour = 9),
            call(jd = 23, hour = 14),
            call(jd = 22, hour = 10),
            call(jd = 21, hour = 9),
        )

        val data = CallReport.build(calls, todayKey)

        assertEquals(listOf(1, 1, 2, 0, 0, 0, 0), data.weekdayDistribution)
        assertEquals(2, data.hourlyDistribution[9])
        assertEquals(1, data.hourlyDistribution[10])
        assertEquals(1, data.hourlyDistribution[14])
    }

    @Test
    fun periodChartsUseHourlyWeekdayAndMonthDayBuckets() {
        val calls = listOf(
            call(jd = 23, hour = 9),
            call(jd = 23, hour = 14),
            call(jd = 22, hour = 10),
            call(jd = 21, hour = 9),
        )

        val data = CallReport.build(calls, todayKey)

        val dayChart = data.periodChart.getValue(ReportPeriod.DAY)
        assertEquals(24, dayChart.size)
        assertEquals(1, dayChart[9])
        assertEquals(1, dayChart[14])

        val weekChart = data.periodChart.getValue(ReportPeriod.WEEK)
        assertEquals(7, weekChart.size)
        assertEquals(1, weekChart[0]) // Saturday 1405/09/21
        assertEquals(1, weekChart[1]) // Sunday 1405/09/22
        assertEquals(2, weekChart[2]) // Monday 1405/09/23

        val monthChart = data.periodChart.getValue(ReportPeriod.MONTH)
        assertEquals(30, monthChart.size)
        assertEquals(2, monthChart[22]) // day 23
        assertEquals(1, monthChart[21])
    }

    @Test
    fun ignoresZeroDatesAndUnsupportedCallTypes() {
        val calls = listOf(
            call(jd = 23, type = 1),
            call(jd = 23, type = 4),
            CallInfo(number = "09120000001", dateLong = 0L, type = 1),
        )

        val data = CallReport.build(calls, todayKey)

        assertEquals(1, data.stats.getValue(ReportPeriod.DAY).total)
        assertEquals(1, data.contacts.size)
    }
}
