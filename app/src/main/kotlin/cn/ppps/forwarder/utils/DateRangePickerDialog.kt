package cn.ppps.forwarder.utils

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import cn.ppps.forwarder.R
import cn.ppps.forwarder.databinding.DialogDateRangeBinding
import com.xuexiang.xui.widget.dialog.materialdialog.DialogAction
import com.xuexiang.xui.widget.dialog.materialdialog.MaterialDialog
import java.util.Locale

/**
 * Range picker over the Persian (Jalali) calendar for the simple call list.
 *
 * Both endpoints are shown at the top; tapping the day grid sets the "from" day first and the "to"
 * day afterwards, and the endpoints stay ordered. "All dates" clears the filter, "Today" selects a
 * single day, so the default filter is today's calls.
 */
object DateRangePickerDialog {

    fun show(activity: Activity, current: DateRange?, onPicked: (DateRange?) -> Unit) {
        if (activity.isFinishing) return

        val binding = DialogDateRangeBinding.inflate(LayoutInflater.from(activity))
        val picker = Picker(binding, current ?: DateRange.today())

        MaterialDialog.Builder(activity)
            .title(R.string.simple_filter_title)
            .customView(binding.root, true)
            .negativeText(R.string.access_close)
            .neutralText(R.string.simple_filter_all_dates)
            .onNeutral { dialog: MaterialDialog?, _: DialogAction? ->
                dialog?.dismiss()
                onPicked(null)
            }
            .positiveText(R.string.simple_filter_apply)
            .onPositive { dialog: MaterialDialog?, _: DialogAction? ->
                dialog?.dismiss()
                onPicked(picker.range)
            }
            .show()
    }

    private class Picker(private val binding: DialogDateRangeBinding, initial: DateRange) {

        private var from = initial.from
        private var to = initial.to
        private var pickFrom = true
        private var year = JalaliDate.yearOf(initial.from)
        private var month = JalaliDate.monthOf(initial.from)

        val range: DateRange
            get() = DateRange.of(from, to)

        init {
            binding.layoutFrom.setOnClickListener { setPickFrom(true) }
            binding.layoutTo.setOnClickListener { setPickFrom(false) }
            binding.btnPrev.setOnClickListener { shiftMonth(-1) }
            binding.btnNext.setOnClickListener { shiftMonth(1) }
            binding.btnToday.setOnClickListener {
                val today = JalaliDate.todayKey()
                from = today
                to = today
                year = JalaliDate.yearOf(today)
                month = JalaliDate.monthOf(today)
                setPickFrom(false)
            }
            render()
        }

        private fun setPickFrom(value: Boolean) {
            pickFrom = value
            render()
        }

        private fun shiftMonth(delta: Int) {
            val (nextYear, nextMonth) = JalaliDate.addMonths(year, month, delta)
            year = nextYear
            month = nextMonth
            render()
        }

        private fun pickDay(day: Int) {
            val key = JalaliDate.key(year, month, day)
            if (pickFrom) {
                from = key
                if (to < from) to = from
                pickFrom = false
            } else {
                to = key
                if (from > to) from = to
            }
            render()
        }

        private fun render() {
            val context = binding.root.context
            binding.tvFrom.text = JalaliDate.formatKey(from)
            binding.tvTo.text = JalaliDate.formatKey(to)
            binding.layoutFrom.background = chipBackground(pickFrom)
            binding.layoutTo.background = chipBackground(!pickFrom)
            binding.tvHint.setText(
                if (pickFrom) R.string.simple_filter_hint_from else R.string.simple_filter_hint_to
            )
            binding.tvMonth.text = String.format(Locale.US, "%04d/%02d", year, month)

            binding.layoutWeeks.removeAllViews()
            val firstOffset = JalaliDate.weekdayOffset(JalaliDate.key(year, month, 1))
            val length = JalaliDate.monthLength(year, month)
            val cells = firstOffset + length
            val weeks = (cells + 6) / 7
            var index = 0
            for (week in 0 until weeks) {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                for (column in 0 until 7) {
                    val day = index - firstOffset + 1
                    if (index >= firstOffset && day <= length) {
                        row.addView(dayCell(day))
                    } else {
                        row.addView(spacerCell())
                    }
                    index++
                }
                binding.layoutWeeks.addView(row)
            }
        }

        private fun dayCell(day: Int): TextView {
            val context = binding.root.context
            val key = JalaliDate.key(year, month, day)
            val cell = TextView(context)
            cell.text = day.toString()
            cell.gravity = Gravity.CENTER
            cell.textSize = 14f
            cell.setTypeface(cell.typeface, Typeface.NORMAL)
            cell.layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                setMargins(dp(1), dp(1), dp(1), dp(1))
            }
            when {
                key == from || key == to -> {
                    cell.background = box("#1976D2")
                    cell.setTextColor(Color.WHITE)
                    cell.setTypeface(cell.typeface, Typeface.BOLD)
                }

                key in from..to -> {
                    cell.background = box("#E3F2FD")
                    cell.setTextColor(Color.parseColor("#1565C0"))
                }

                else -> cell.setTextColor(Color.parseColor("#37474F"))
            }
            cell.setOnClickListener { pickDay(day) }
            return cell
        }

        private fun spacerCell(): View = View(binding.root.context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
        }

        private fun chipBackground(active: Boolean): GradientDrawable = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(Color.parseColor(if (active) "#E3F2FD" else "#EEF3F7"))
            if (active) setStroke(dp(2), Color.parseColor("#1976D2"))
        }

        private fun box(color: String): GradientDrawable = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(Color.parseColor(color))
        }

        private fun dp(value: Int): Int =
            (binding.root.resources.displayMetrics.density * value).toInt()
    }
}
