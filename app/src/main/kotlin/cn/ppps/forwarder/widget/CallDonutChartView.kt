package cn.ppps.forwarder.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/** Donut chart for incoming / outgoing / missed call shares. */
class CallDonutChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var incoming = 0
    private var outgoing = 0
    private var missed = 0

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#ECEFF1")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#212121")
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    fun setData(incoming: Int, outgoing: Int, missed: Int) {
        this.incoming = incoming
        this.outgoing = outgoing
        this.missed = missed
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return

        val size = min(width, height)
        val stroke = size * 0.18f
        val radius = (size - stroke) / 2f - dp(2f)
        val centerX = width / 2f
        val centerY = height / 2f
        val rect = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)

        arcPaint.strokeWidth = stroke
        trackPaint.strokeWidth = stroke
        canvas.drawCircle(centerX, centerY, radius, trackPaint)

        val total = incoming + outgoing + missed
        if (total > 0) {
            var start = -90f
            val slices = listOf(
                incoming to Color.parseColor("#2E7D32"),
                outgoing to Color.parseColor("#1E88E5"),
                missed to Color.parseColor("#E53935"),
            )
            for ((value, color) in slices) {
                if (value <= 0) continue
                val sweep = 360f * value / total
                arcPaint.color = color
                canvas.drawArc(rect, start, sweep, false, arcPaint)
                start += sweep
            }
        }

        centerPaint.textSize = size * 0.22f
        val baseline = centerY - (centerPaint.descent() + centerPaint.ascent()) / 2f
        canvas.drawText(total.toString(), centerX, baseline, centerPaint)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
