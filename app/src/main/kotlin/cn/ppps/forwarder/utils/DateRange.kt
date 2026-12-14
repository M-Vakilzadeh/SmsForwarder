package cn.ppps.forwarder.utils

/**
 * Inclusive range of Jalali date keys (see [JalaliDate.key]) used by the simple call list filter.
 *
 * The default is today only, so opening the app shows today's calls.
 */
data class DateRange(val from: Int, val to: Int) {

    fun contains(key: Int): Boolean = key in from..to

    fun isSingleDay(): Boolean = from == to

    fun label(): String =
        if (isSingleDay()) JalaliDate.formatKey(from)
        else JalaliDate.formatKey(from) + " - " + JalaliDate.formatKey(to)

    companion object {
        /** Builds a range from two endpoints in any order. */
        fun of(first: Int, second: Int): DateRange =
            if (first <= second) DateRange(first, second) else DateRange(second, first)

        fun today(now: Long = System.currentTimeMillis()): DateRange =
            JalaliDate.todayKey(now).let { DateRange(it, it) }
    }
}
