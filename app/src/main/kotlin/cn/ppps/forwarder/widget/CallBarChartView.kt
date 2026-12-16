package cn.ppps.forwarder.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import cn.ppps.forwarder.utils.ChartPoint
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Lightweight vertical bar chart used by the call report cards. */
class CallBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var points: List<ChartPoint> = emptyList()
    private var barColor: Int = Color.parseColor("#299EE3")
    private var emptyText: String = ""

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = barColor
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E3EAF2")
        strokeWidth = dp(1f)
        style = Paint.Style.STROKE
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#78909C")
        textSize = sp(9f)
        textAlign = Paint.Align.CENTER
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#455A64")
        textSize = sp(9f)
        textAlign = Paint.Align.CENTER
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9E9E9E")
        textSize = sp(11f)
        textAlign = Paint.Align.CENTER
    }

    fun setData(data: List<ChartPoint>, color: Int = Color.parseColor("#299EE3"), empty: String = "") {
        points = data
        barColor = color
        emptyText = empty
        barPaint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return

        val left = dp(2f)
        val right = width - dp(2f)
        val bottom = height - sp(13f)
        val top = sp(14f)
        val chartHeight = (bottom - top).coerceAtLeast(1f)

        for (i in 0..2) {
            val y = top + chartHeight * i / 2f
            canvas.drawLine(left, y, right, y, gridPaint)
        }

        val maxValue = points.maxOfOrNull { it.value } ?: 0
        if (points.isEmpty() || maxValue <= 0) {
            if (emptyText.isNotEmpty()) {
                val baseline = top + chartHeight / 2f - (emptyPaint.descent() + emptyPaint.ascent()) / 2f
                canvas.drawText(emptyText, left + (right - left) / 2f, baseline, emptyPaint)
            }
            return
        }

        val count = points.size
        val slot = (right - left) / count
        val barWidth = min(slot * 0.62f, dp(18f)).coerceAtLeast(dp(2f))
        val corner = min(dp(3f), barWidth / 2f)
        val showValues = count <= 10

        val maxLabelWidth = points.maxOf { labelPaint.measureText(it.label) }
        val maxLabels = (width / (maxLabelWidth * 1.2f + dp(4f))).toInt().coerceAtLeast(2)
        val labelStep = ceil(count / maxLabels.toFloat()).toInt().coerceAtLeast(1)

        for (index in points.indices) {
            val point = points[index]
            val centerX = left + slot * (index + 0.5f)
            val barHeight = if (point.value <= 0) 0f else {
                max(chartHeight * point.value / maxValue.toFloat(), dp(1.5f))
            }
            val barTop = bottom - barHeight
            if (point.value > 0) {
                val rect = RectF(
                    centerX - barWidth / 2f,
                    barTop,
                    centerX + barWidth / 2f,
                    bottom,
                )
                canvas.drawRoundRect(rect, corner, corner, barPaint)
            }
            if (showValues && point.value > 0) {
                canvas.drawText(point.value.toString(), centerX, barTop - dp(2f), valuePaint)
            }
            if (index % labelStep == 0) {
                val labelX = if (maxLabelWidth * 2f >= right - left) {
                    centerX
                } else {
                    centerX.coerceIn(left + maxLabelWidth / 2f, right - maxLabelWidth / 2f)
                }
                canvas.drawText(point.label, labelX, height - dp(2f), labelPaint)
            }
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun sp(value: Float): Float = value * resources.displayMetrics.scaledDensity
}
