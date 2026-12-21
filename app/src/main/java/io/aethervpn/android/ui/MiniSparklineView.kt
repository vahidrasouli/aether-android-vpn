package io.aethervpn.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.sqrt

object SparklineMath {
    fun sanitizeSample(value: Float): Float =
        if (value.isFinite() && value > 0f) value else 0f

    fun normalizeSamples(values: List<Float>): List<Float> {
        if (values.isEmpty()) return emptyList()
        val sanitized = values.map { sanitizeSample(it) }
        val maxVal = sanitized.maxOrNull() ?: 0f
        if (maxVal <= 0f) return List(sanitized.size) { 0f }
        return sanitized.map { v -> (v / maxVal).coerceIn(0f, 1f) }
    }

    /**
     * Spike-resistant smooth normalization using square-root compression.
     * Keeps normal traffic readable alongside brief spikes while mapping
     * zero/invalid inputs cleanly to 0f and max to 1f.
     */
    fun normalizeSamplesSmooth(values: List<Float>): List<Float> {
        if (values.isEmpty()) return emptyList()
        val sanitized = FloatArray(values.size) { i -> sanitizeSample(values[i]) }
        val out = FloatArray(values.size)
        normalizeIntoSmooth(sanitized, values.size, out)
        return out.toList()
    }

    /**
     * Zero-allocation smooth normalization into [out].
     * Caller ensures `src.size >= count` and `out.size >= count`.
     */
    fun normalizeIntoSmooth(src: FloatArray, count: Int, out: FloatArray) {
        if (count <= 0) return
        var maxVal = 0f
        for (i in 0 until count) {
            val v = sanitizeSample(src[i])
            if (v > maxVal) maxVal = v
        }
        if (maxVal <= 0f) {
            for (i in 0 until count) out[i] = 0f
            return
        }
        val invMax = 1f / maxVal
        for (i in 0 until count) {
            val ratio = (sanitizeSample(src[i]) * invMax).coerceIn(0f, 1f)
            out[i] = sqrt(ratio)
        }
    }
}

/**
 * Lightweight, zero-allocation-in-onDraw mini sparkline chart.
 * Renders a smooth cubic Bezier line with a compact endpoint dot
 * (no grid, axes, legends, or heavy gradient fill).
 */
class MiniSparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val maxSamples = 18
    private val samples = FloatArray(maxSamples)
    private val normalized = FloatArray(maxSamples)
    private var sampleCount = 0

    private val density = resources.displayMetrics.density
    private val dotRadiusPx = 1.2f * density
    private val strokeWidthPx = (0.6f * density).coerceAtLeast(1f)

    private val linePath = Path()
    private var strokeColor: Int = Color.parseColor("#91CFC8")

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = strokeColor
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = strokeColor
    }

    fun setLineColor(color: Int) {
        if (strokeColor == color) return
        strokeColor = color
        strokePaint.color = color
        dotPaint.color = color
        invalidate()
    }

    fun pushSample(value: Float) {
        val clamped = SparklineMath.sanitizeSample(value)
        if (sampleCount >= maxSamples) {
            // Skip redundant redraw when the entire visible window already matches the new sample.
            var allEqual = true
            for (i in 0 until sampleCount) {
                if (samples[i] != clamped) {
                    allEqual = false
                    break
                }
            }
            if (allEqual) return

            System.arraycopy(samples, 1, samples, 0, maxSamples - 1)
            samples[maxSamples - 1] = clamped
        } else {
            samples[sampleCount] = clamped
            sampleCount++
        }
        invalidate()
    }

    fun reset() {
        if (sampleCount > 0) {
            samples.fill(0f)
            sampleCount = 0
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = (width - paddingLeft - paddingRight).toFloat()
        val h = (height - paddingTop - paddingBottom).toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = dotRadiusPx + strokeWidthPx * 0.5f
        val drawLeft = paddingLeft + pad
        val drawRight = paddingLeft + w - pad
        val drawWidth = (drawRight - drawLeft).coerceAtLeast(1f)
        val usableH = (h - pad * 2f).coerceAtLeast(1f)
        val baseY = paddingTop + h - pad

        if (sampleCount < 2) {
            canvas.drawLine(drawLeft, baseY, drawRight, baseY, strokePaint)
            if (sampleCount == 1) {
                canvas.drawCircle(drawRight, baseY, dotRadiusPx, dotPaint)
            }
            return
        }

        SparklineMath.normalizeIntoSmooth(samples, sampleCount, normalized)

        linePath.reset()
        val stepX = drawWidth / (sampleCount - 1)

        var prevX = drawLeft
        var prevY = baseY - normalized[0] * usableH
        linePath.moveTo(prevX, prevY)

        for (i in 1 until sampleCount) {
            val x = drawLeft + i * stepX
            val y = baseY - normalized[i] * usableH
            val midX = (prevX + x) * 0.5f
            linePath.cubicTo(midX, prevY, midX, y, x, y)
            prevX = x
            prevY = y
        }

        canvas.drawPath(linePath, strokePaint)
        canvas.drawCircle(prevX, prevY, dotRadiusPx, dotPaint)
    }

    companion object {
        fun normalizeSamples(values: List<Float>): List<Float> =
            SparklineMath.normalizeSamples(values)
    }
}
