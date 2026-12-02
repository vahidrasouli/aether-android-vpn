package io.aethervpn.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

object SparklineMath {
    fun normalizeSamples(values: List<Float>): List<Float> {
        if (values.isEmpty()) return emptyList()
        val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        if (maxVal <= 0f) return List(values.size) { 0f }
        return values.map { v ->
            val safe = if (v.isFinite() && v > 0f) v else 0f
            (safe / maxVal).coerceIn(0f, 1f)
        }
    }
}

/**
 * Lightweight, zero-allocation-in-onDraw mini sparkline chart.
 * Renders a smooth cubic Bezier curve with a soft translucent gradient fill underneath.
 */
class MiniSparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val maxSamples = 18
    private val samples = ArrayList<Float>(maxSamples)
    private val linePath = Path()
    private val fillPath = Path()

    private var strokeColor: Int = Color.parseColor("#00D4FF")

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = strokeColor
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun setLineColor(color: Int) {
        strokeColor = color
        strokePaint.color = color
        rebuildFillShader(height)
        invalidate()
    }

    fun pushSample(value: Float) {
        val clamped = if (value.isFinite() && value > 0f) value else 0f
        if (samples.size >= maxSamples) {
            samples.removeAt(0)
        }
        samples.add(clamped)
        invalidate()
    }

    fun reset() {
        if (samples.isNotEmpty()) {
            samples.clear()
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildFillShader(h)
    }

    private fun rebuildFillShader(h: Int) {
        if (h <= 0) return
        val topColor = (strokeColor and 0x00FFFFFF) or 0x44000000
        val bottomColor = strokeColor and 0x00FFFFFF
        fillPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            topColor,
            bottomColor,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = (width - paddingLeft - paddingRight).toFloat()
        val h = (height - paddingTop - paddingBottom).toFloat()
        if (w <= 0f || h <= 0f) return

        val normalized = SparklineMath.normalizeSamples(samples)
        if (normalized.size < 2) {
            val y = paddingTop + h * 0.85f
            canvas.drawLine(paddingLeft.toFloat(), y, paddingLeft + w, y, strokePaint)
            return
        }

        linePath.reset()
        fillPath.reset()

        val count = normalized.size
        val stepX = w / (count - 1).coerceAtLeast(1)
        val usableH = h * 0.80f
        val baseY = paddingTop + h * 0.90f

        var prevX = paddingLeft.toFloat()
        var prevY = baseY - normalized[0] * usableH
        linePath.moveTo(prevX, prevY)
        fillPath.moveTo(prevX, paddingTop + h)
        fillPath.lineTo(prevX, prevY)

        for (i in 1 until count) {
            val x = paddingLeft + i * stepX
            val y = baseY - normalized[i] * usableH
            val midX = (prevX + x) * 0.5f
            linePath.cubicTo(midX, prevY, midX, y, x, y)
            fillPath.cubicTo(midX, prevY, midX, y, x, y)
            prevX = x
            prevY = y
        }

        fillPath.lineTo(prevX, paddingTop + h)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, strokePaint)
    }

    companion object {
        fun normalizeSamples(values: List<Float>): List<Float> {
            if (values.isEmpty()) return emptyList()
            val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            if (maxVal <= 0f) return List(values.size) { 0f }
            return values.map { v ->
                val safe = if (v.isFinite() && v > 0f) v else 0f
                (safe / maxVal).coerceIn(0f, 1f)
            }
        }
    }
}
