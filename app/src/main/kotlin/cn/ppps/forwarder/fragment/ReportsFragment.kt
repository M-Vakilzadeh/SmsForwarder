package cn.ppps.forwarder.fragment

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.text.BidiFormatter
import androidx.lifecycle.lifecycleScope
import cn.ppps.forwarder.App
import cn.ppps.forwarder.R
import cn.ppps.forwarder.activity.MainActivity
import cn.ppps.forwarder.core.BaseFragment
import cn.ppps.forwarder.databinding.FragmentReportsBinding
import cn.ppps.forwarder.entity.CallInfo
import cn.ppps.forwarder.utils.AccessCheck
import cn.ppps.forwarder.utils.AccessId
import cn.ppps.forwarder.utils.AccessSetupDialog
import cn.ppps.forwarder.utils.CallReport
import cn.ppps.forwarder.utils.ChartPoint
import cn.ppps.forwarder.utils.ContactStat
import cn.ppps.forwarder.utils.JalaliDate
import cn.ppps.forwarder.utils.Log
import cn.ppps.forwarder.utils.PhoneUtils
import cn.ppps.forwarder.utils.ReportData
import cn.ppps.forwarder.utils.ReportPeriod
import com.xuexiang.xpage.annotation.Page
import com.xuexiang.xui.widget.actionbar.TitleBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Call report tab: counts per day/week/month, per-contact rankings for all three ranges,
 * call-type shares and several trend/distribution charts built from the device call log.
 */
@Page(name = "Call reports")
class ReportsFragment : BaseFragment<FragmentReportsBinding?>() {

    private var period: ReportPeriod = ReportPeriod.WEEK
    private var calls: List<CallInfo> = emptyList()
    private var report: ReportData? = null
    private var loadJob: Job? = null

    override fun viewBindingInflate(inflater: LayoutInflater, container: ViewGroup): FragmentReportsBinding =
        FragmentReportsBinding.inflate(inflater, container, false)

    // Reports draws its own compact header, like the simple call list
    override fun initTitle(): TitleBar? = null

    override fun initViews() {
        render()
    }

    override fun initListeners() {
        val binding = binding ?: return
        binding.btnMenu.setOnClickListener { (activity as? MainActivity)?.openMenu() }
        binding.btnRefresh.setOnClickListener { loadCalls() }
        binding.btnPeriodDay.setOnClickListener { selectPeriod(ReportPeriod.DAY) }
        binding.btnPeriodWeek.setOnClickListener { selectPeriod(ReportPeriod.WEEK) }
        binding.btnPeriodMonth.setOnClickListener { selectPeriod(ReportPeriod.MONTH) }
        binding.tvReportsPermission.setOnClickListener { showAccessDialog() }
    }

    override fun onResume() {
        super.onResume()
        if (binding == null) return
        loadCalls()
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        super.onDestroyView()
    }

    private fun showAccessDialog() {
        AccessSetupDialog.show(requireActivity()) {
            if (binding != null) loadCalls()
        }
    }

    private fun selectPeriod(selected: ReportPeriod) {
        if (period == selected) return
        period = selected
        render()
    }

    private fun loadCalls() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val hasCallLog = AccessCheck.isRuntimeGranted(App.context, AccessId.CALL_LOG)
            if (!hasCallLog) {
                calls = emptyList()
                report = withContext(Dispatchers.Default) {
                    CallReport.build(emptyList(), JalaliDate.todayKey())
                }
                if (binding != null) render()
                return@launch
            }
            val loaded = withContext(Dispatchers.IO) {
                try {
                    CallReport.valid(PhoneUtils.getCallInfoList(0, MAX_REPORT_CALLS, 0, null))
                } catch (e: Exception) {
                    Log.w("ReportsFragment", "Loading calls failed: ${e.message}")
                    emptyList()
                }
            }
            val data = withContext(Dispatchers.Default) {
                CallReport.build(loaded, JalaliDate.todayKey())
            }
            calls = loaded
            report = data
            if (binding != null) render()
        }
    }

    private fun render() {
        val binding = binding ?: return
        val hasCallLog = AccessCheck.isRuntimeGranted(App.context, AccessId.CALL_LOG)
        binding.tvReportsPermission.visibility = if (hasCallLog) View.GONE else View.VISIBLE

        val data = report ?: CallReport.build(calls, JalaliDate.todayKey())
        val day = data.stats.getValue(ReportPeriod.DAY)
        val week = data.stats.getValue(ReportPeriod.WEEK)
        val month = data.stats.getValue(ReportPeriod.MONTH)

        binding.tvTodayCount.text = day.total.toString()
        binding.tvTodaySub.text = getString(R.string.reports_summary_sub, day.incoming, day.outgoing, day.missed)
        binding.tvWeekCount.text = week.total.toString()
        binding.tvWeekSub.text = getString(R.string.reports_summary_sub, week.incoming, week.outgoing, week.missed)
        binding.tvMonthCount.text = month.total.toString()
        binding.tvMonthSub.text = getString(R.string.reports_summary_sub, month.incoming, month.outgoing, month.missed)

        stylePeriodButtons()
        renderSelectedPeriod(data)
        renderContacts(data)
        renderTrendCharts(data)
    }

    private fun stylePeriodButtons() {
        val binding = binding ?: return
        stylePeriodButton(binding.btnPeriodDay, period == ReportPeriod.DAY)
        stylePeriodButton(binding.btnPeriodWeek, period == ReportPeriod.WEEK)
        stylePeriodButton(binding.btnPeriodMonth, period == ReportPeriod.MONTH)
    }

    private fun stylePeriodButton(view: TextView, active: Boolean) {
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(8).toFloat()
            setColor(if (active) PERIOD_ACTIVE_BG else Color.TRANSPARENT)
        }
        view.setTextColor(if (active) Color.WHITE else Color.parseColor("#455A64"))
        view.isSelected = active
    }

    private fun renderSelectedPeriod(data: ReportData) {
        val binding = binding ?: return
        val stats = data.stats.getValue(period)
        val empty = getString(R.string.reports_chart_empty)
        val weekLabels = weekdayLabels()

        binding.tvPeriodTitle.text = getString(R.string.reports_period_title, periodLabel(period))
        binding.tvStatTotal.text = stats.total.toString()
        binding.tvStatDuration.text = formatDuration(stats.totalDurationSeconds)
        binding.tvStatContacts.text = stats.uniqueContacts.toString()
        binding.tvStatTypes.text = getString(
            R.string.reports_stats_types,
            stats.incoming,
            stats.outgoing,
            stats.missed,
        )
        val busiestHour = if (stats.busiestHour >= 0) {
            String.format(Locale.US, "%02d:00", stats.busiestHour)
        } else {
            EMPTY_VALUE
        }
        val busiestWeekday = if (stats.busiestWeekday in weekLabels.indices) {
            weekLabels[stats.busiestWeekday]
        } else {
            EMPTY_VALUE
        }
        binding.tvStatInsight.text = getString(R.string.reports_stats_insight, busiestHour, busiestWeekday)

        binding.tvChartPeriodTitle.text = when (period) {
            ReportPeriod.DAY -> getString(R.string.reports_chart_period_day)
            ReportPeriod.WEEK -> getString(R.string.reports_chart_period_week)
            ReportPeriod.MONTH -> getString(R.string.reports_chart_period_month)
        }
        val periodPoints = when (period) {
            ReportPeriod.DAY -> data.periodChart.getValue(ReportPeriod.DAY).mapIndexed { index, value ->
                ChartPoint(String.format(Locale.US, "%02d", index), value)
            }
            ReportPeriod.WEEK -> data.periodChart.getValue(ReportPeriod.WEEK).mapIndexed { index, value ->
                ChartPoint(weekLabels[index], value)
            }
            ReportPeriod.MONTH -> data.periodChart.getValue(ReportPeriod.MONTH).mapIndexed { index, value ->
                ChartPoint((index + 1).toString(), value)
            }
        }
        binding.chartPeriod.setData(periodPoints, periodColor(period), empty)

        binding.chartDonut.setData(stats.incoming, stats.outgoing, stats.missed)
        val total = stats.total
        binding.tvTypeIncoming.text = getString(
            R.string.reports_type_incoming,
            stats.incoming,
            percent(stats.incoming, total),
        )
        binding.tvTypeOutgoing.text = getString(
            R.string.reports_type_outgoing,
            stats.outgoing,
            percent(stats.outgoing, total),
        )
        binding.tvTypeMissed.text = getString(
            R.string.reports_type_missed,
            stats.missed,
            percent(stats.missed, total),
        )
    }

    private fun renderContacts(data: ReportData) {
        val binding = binding ?: return
        val stats = data.stats.getValue(period)
        val contacts = data.contacts
            .filter { it.count(period) > 0 }
            .sortedWith(
                compareByDescending<ContactStat> { it.count(period) }
                    .thenByDescending { it.monthCount }
                    .thenByDescending { it.weekCount }
                    .thenByDescending { it.dayCount }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        val displayed = contacts.take(MAX_CONTACTS)
        binding.tvContactsSubtitle.text = getString(
            R.string.reports_contacts_subtitle,
            periodLabel(period),
            stats.uniqueContacts,
        )
        binding.layoutContacts.removeAllViews()
        binding.tvContactsEmpty.visibility = if (displayed.isEmpty()) View.VISIBLE else View.GONE
        val maxCount = displayed.maxOfOrNull { it.count(period) } ?: 1
        val color = periodColor(period)
        val context = requireContext()
        for (contact in displayed) {
            binding.layoutContacts.addView(contactRow(context, contact, maxCount, color))
        }
    }

    private fun contactRow(context: android.content.Context, contact: ContactStat, maxCount: Int, color: Int): View {
        val count = contact.count(period)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }

        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val displayName = contact.name.trim().ifBlank {
            contact.number.trim().ifBlank { context.getString(R.string.unknown_number) }
        }
        val nameView = TextView(context).apply {
            text = BidiFormatter.getInstance().unicodeWrap(displayName)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#212121"))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val countView = TextView(context).apply {
            text = context.getString(R.string.reports_contact_calls, count)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(color)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            params.marginStart = dp(8)
            layoutParams = params
        }
        top.addView(nameView)
        top.addView(countView)

        val track = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(TRACK_BG)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(6),
            ).apply { topMargin = dp(4) }
        }
        val fill = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(color)
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, count.toFloat().coerceAtLeast(0.001f))
        }
        track.addView(fill)
        val rest = maxCount - count
        if (rest > 0) {
            val spacer = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, rest.toFloat())
            }
            track.addView(spacer)
        }

        val breakdown = TextView(context).apply {
            text = context.getString(R.string.reports_contact_breakdown, contact.dayCount, contact.weekCount, contact.monthCount)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(Color.parseColor("#78909C"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(3) }
        }

        container.addView(top)
        container.addView(track)
        container.addView(breakdown)
        return container
    }

    private fun renderTrendCharts(data: ReportData) {
        val binding = binding ?: return
        val empty = getString(R.string.reports_chart_empty)
        val weekLabels = weekdayLabels()

        binding.chartDaily.setData(data.dailyTrend, Color.parseColor("#299EE3"), empty)
        binding.chartWeekly.setData(data.weeklyTrend, Color.parseColor("#00897B"), empty)
        binding.chartMonthly.setData(data.monthlyTrend, Color.parseColor("#7E57C2"), empty)

        val weekdayPoints = data.weekdayDistribution.mapIndexed { index, value ->
            ChartPoint(weekLabels[index], value)
        }
        binding.chartWeekday.setData(weekdayPoints, Color.parseColor("#F57C00"), empty)

        val hourlyPoints = data.hourlyDistribution.mapIndexed { index, value ->
            ChartPoint(String.format(Locale.US, "%02d", index), value)
        }
        binding.chartHourly.setData(hourlyPoints, Color.parseColor("#5C6BC0"), empty)
    }

    private fun weekdayLabels(): Array<String> = arrayOf(
        getString(R.string.simple_week_sat),
        getString(R.string.simple_week_sun),
        getString(R.string.simple_week_mon),
        getString(R.string.simple_week_tue),
        getString(R.string.simple_week_wed),
        getString(R.string.simple_week_thu),
        getString(R.string.simple_week_fri),
    )

    private fun periodLabel(value: ReportPeriod): String = when (value) {
        ReportPeriod.DAY -> getString(R.string.reports_period_day)
        ReportPeriod.WEEK -> getString(R.string.reports_period_week)
        ReportPeriod.MONTH -> getString(R.string.reports_period_month)
    }

    private fun periodColor(value: ReportPeriod): Int = when (value) {
        ReportPeriod.DAY -> Color.parseColor("#299EE3")
        ReportPeriod.WEEK -> Color.parseColor("#00897B")
        ReportPeriod.MONTH -> Color.parseColor("#7E57C2")
    }

    private fun percent(part: Int, total: Int): Int =
        if (total <= 0) 0 else Math.round(part * 100.0 / total).toInt()

    private fun formatDuration(seconds: Int): String = when {
        seconds >= 3600 -> getString(R.string.reports_duration_hms, seconds / 3600, (seconds % 3600) / 60)
        seconds >= 60 -> getString(R.string.reports_duration_ms, seconds / 60, seconds % 60)
        else -> getString(R.string.reports_duration_s, seconds)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private companion object {
        private const val MAX_REPORT_CALLS = 20000
        private const val MAX_CONTACTS = 50
        private const val EMPTY_VALUE = "-"
        private const val PERIOD_ACTIVE_BG = 0xFF299EE3.toInt()
        private const val TRACK_BG = 0xFFECEFF1.toInt()
    }
}
