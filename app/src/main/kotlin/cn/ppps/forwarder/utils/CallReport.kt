package cn.ppps.forwarder.utils

import cn.ppps.forwarder.entity.CallInfo
import java.util.Calendar
import java.util.Locale

/** The three ranges offered by the call report screen. */
enum class ReportPeriod { DAY, WEEK, MONTH }

data class ChartPoint(val label: String, val value: Int)

data class PeriodStats(
    val total: Int = 0,
    val incoming: Int = 0,
    val outgoing: Int = 0,
    val missed: Int = 0,
    val totalDurationSeconds: Int = 0,
    val uniqueContacts: Int = 0,
    val busiestHour: Int = -1,
    val busiestHourCount: Int = 0,
    val busiestWeekday: Int = -1,
    val busiestWeekdayCount: Int = 0,
)

data class ContactStat(
    val name: String,
    val number: String,
    val dayCount: Int,
    val weekCount: Int,
    val monthCount: Int,
    val durationSeconds: Int,
) {
    fun count(period: ReportPeriod): Int = when (period) {
        ReportPeriod.DAY -> dayCount
        ReportPeriod.WEEK -> weekCount
        ReportPeriod.MONTH -> monthCount
    }
}

data class ReportData(
    val todayKey: Int,
    val stats: Map<ReportPeriod, PeriodStats>,
    val contacts: List<ContactStat>,
    val dailyTrend: List<ChartPoint>,
    val weeklyTrend: List<ChartPoint>,
    val monthlyTrend: List<ChartPoint>,
    val weekdayDistribution: List<Int>,
    val hourlyDistribution: List<Int>,
    val periodChart: Map<ReportPeriod, List<Int>>,
)

/**
 * Pure aggregation of call log entries for the call report screen.
 *
 * Weeks start on Saturday (the Persian week) and months follow the Jalali calendar.
 */
object CallReport {

    fun valid(calls: List<CallInfo>): List<CallInfo> =
        calls.filter { it.dateLong > 0L && it.type in 1..3 }

    fun weekStartKey(todayKey: Int): Int =
        JalaliDate.addDays(todayKey, -JalaliDate.weekdayOffset(todayKey))

    fun build(rawCalls: List<CallInfo>, todayKey: Int = JalaliDate.todayKey()): ReportData {
        val weekdayCache = HashMap<Int, Int>()
        val entries = valid(rawCalls).map { call ->
            val dayKey = JalaliDate.key(call.dateLong)
            val weekday = weekdayCache.getOrPut(dayKey) { JalaliDate.weekdayOffset(dayKey) }
            val hour = Calendar.getInstance().apply { timeInMillis = call.dateLong }.get(Calendar.HOUR_OF_DAY)
            Entry(call, dayKey, hour, weekday)
        }

        val todayYear = JalaliDate.yearOf(todayKey)
        val todayMonth = JalaliDate.monthOf(todayKey)
        val weekStart = weekStartKey(todayKey)
        val weekEnd = JalaliDate.addDays(weekStart, 6)

        fun inDay(entry: Entry): Boolean = entry.dayKey == todayKey
        fun inWeek(entry: Entry): Boolean = entry.dayKey in weekStart..weekEnd
        fun inMonth(entry: Entry): Boolean =
            JalaliDate.yearOf(entry.dayKey) == todayYear && JalaliDate.monthOf(entry.dayKey) == todayMonth

        val dayEntries = entries.filter(::inDay)
        val weekEntries = entries.filter(::inWeek)
        val monthEntries = entries.filter(::inMonth)

        val stats = mapOf(
            ReportPeriod.DAY to statsOf(dayEntries),
            ReportPeriod.WEEK to statsOf(weekEntries),
            ReportPeriod.MONTH to statsOf(monthEntries),
        )

        val contacts = buildContacts(entries, ::inDay, ::inWeek, ::inMonth)

        val dailyTrend = (13 downTo 0).map { offset ->
            val day = JalaliDate.addDays(todayKey, -offset)
            ChartPoint(shortDayLabel(day), entries.count { it.dayKey == day })
        }

        val weeklyTrend = (7 downTo 0).map { offset ->
            val start = JalaliDate.addDays(weekStart, -7 * offset)
            val end = JalaliDate.addDays(start, 6)
            ChartPoint(shortDayLabel(start), entries.count { it.dayKey in start..end })
        }

        val monthlyTrend = (5 downTo 0).map { offset ->
            val (year, month) = JalaliDate.addMonths(todayYear, todayMonth, -offset)
            ChartPoint(
                String.format(Locale.US, "%02d/%02d", year % 100, month),
                entries.count {
                    JalaliDate.yearOf(it.dayKey) == year && JalaliDate.monthOf(it.dayKey) == month
                },
            )
        }

        val last30Start = JalaliDate.addDays(todayKey, -29)
        val recent = entries.filter { it.dayKey in last30Start..todayKey }
        val weekdayDistribution = IntArray(7)
        val hourlyDistribution = IntArray(24)
        for (entry in recent) {
            weekdayDistribution[entry.weekday]++
            hourlyDistribution[entry.hour]++
        }

        val periodChart = mapOf(
            ReportPeriod.DAY to periodBuckets(dayEntries, 24) { it.hour },
            ReportPeriod.WEEK to periodBuckets(weekEntries, 7) { it.weekday },
            ReportPeriod.MONTH to periodBuckets(
                monthEntries,
                JalaliDate.monthLength(todayYear, todayMonth),
            ) { JalaliDate.dayOf(it.dayKey) - 1 },
        )

        return ReportData(
            todayKey = todayKey,
            stats = stats,
            contacts = contacts,
            dailyTrend = dailyTrend,
            weeklyTrend = weeklyTrend,
            monthlyTrend = monthlyTrend,
            weekdayDistribution = weekdayDistribution.toList(),
            hourlyDistribution = hourlyDistribution.toList(),
            periodChart = periodChart,
        )
    }

    private data class Entry(
        val call: CallInfo,
        val dayKey: Int,
        val hour: Int,
        val weekday: Int,
    )

    private class ContactAccumulator(
        var name: String,
        var number: String,
        var dayCount: Int = 0,
        var weekCount: Int = 0,
        var monthCount: Int = 0,
        var durationSeconds: Int = 0,
    )

    private fun statsOf(entries: List<Entry>): PeriodStats {
        var incoming = 0
        var outgoing = 0
        var missed = 0
        var duration = 0
        val contacts = HashSet<String>()
        val hourly = IntArray(24)
        val weekly = IntArray(7)
        for (entry in entries) {
            when (entry.call.type) {
                1 -> incoming++
                2 -> outgoing++
                3 -> missed++
            }
            duration += entry.call.duration.coerceAtLeast(0)
            contacts.add(contactKey(entry.call))
            hourly[entry.hour]++
            weekly[entry.weekday]++
        }
        val busiestHour = hourly.indices.maxByOrNull { hourly[it] }?.takeIf { hourly[it] > 0 } ?: -1
        val busiestWeekday = weekly.indices.maxByOrNull { weekly[it] }?.takeIf { weekly[it] > 0 } ?: -1
        return PeriodStats(
            total = entries.size,
            incoming = incoming,
            outgoing = outgoing,
            missed = missed,
            totalDurationSeconds = duration,
            uniqueContacts = contacts.size,
            busiestHour = busiestHour,
            busiestHourCount = if (busiestHour >= 0) hourly[busiestHour] else 0,
            busiestWeekday = busiestWeekday,
            busiestWeekdayCount = if (busiestWeekday >= 0) weekly[busiestWeekday] else 0,
        )
    }

    private fun buildContacts(
        entries: List<Entry>,
        inDay: (Entry) -> Boolean,
        inWeek: (Entry) -> Boolean,
        inMonth: (Entry) -> Boolean,
    ): List<ContactStat> {
        val grouped = LinkedHashMap<String, ContactAccumulator>()
        for (entry in entries) {
            val key = contactKey(entry.call)
            val accumulator = grouped.getOrPut(key) {
                ContactAccumulator(
                    name = entry.call.name.trim(),
                    number = entry.call.number.trim(),
                )
            }
            val incomingName = entry.call.name.trim()
            if (incomingName.isNotEmpty()) accumulator.name = incomingName
            if (accumulator.number.isEmpty()) accumulator.number = entry.call.number.trim()
            if (inDay(entry)) accumulator.dayCount++
            if (inWeek(entry)) accumulator.weekCount++
            if (inMonth(entry)) accumulator.monthCount++
            accumulator.durationSeconds += entry.call.duration.coerceAtLeast(0)
        }
        return grouped.values
            .filter { it.dayCount > 0 || it.weekCount > 0 || it.monthCount > 0 }
            .map {
                ContactStat(
                    name = it.name,
                    number = it.number,
                    dayCount = it.dayCount,
                    weekCount = it.weekCount,
                    monthCount = it.monthCount,
                    durationSeconds = it.durationSeconds,
                )
            }
            .sortedWith(
                compareByDescending<ContactStat> { it.monthCount }
                    .thenByDescending { it.weekCount }
                    .thenByDescending { it.dayCount }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
    }

    private fun contactKey(call: CallInfo): String {
        val number = call.number.trim()
        if (number.isNotEmpty()) return number
        val name = call.name.trim()
        return if (name.isNotEmpty()) "name:$name" else "unknown"
    }

    private fun periodBuckets(entries: List<Entry>, size: Int, indexOf: (Entry) -> Int): List<Int> {
        val buckets = IntArray(size)
        for (entry in entries) {
            val index = indexOf(entry)
            if (index in 0 until size) buckets[index]++
        }
        return buckets.toList()
    }

    private fun shortDayLabel(dayKey: Int): String = String.format(
        Locale.US,
        "%02d/%02d",
        JalaliDate.monthOf(dayKey),
        JalaliDate.dayOf(dayKey),
    )
}
