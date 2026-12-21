package io.aethervpn.android.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/**
 * Lightweight phonebook-style fast-scroll thumb for RecyclerView.
 *
 * - Subtle thin pill (`#596372`) when idle; auto-fades cleanly after inactivity.
 * - Expands (`#91CFC8`) with a matte position bubble while grabbed/dragged.
 * - Generous 32dp invisible touch zone on the right edge so row taps are not triggered.
 * - Zero per-frame allocations inside [onDrawOver].
 */
class FastScrollDecoration(
    private val recyclerView: RecyclerView
) : RecyclerView.ItemDecoration(), RecyclerView.OnItemTouchListener {

    private val density = recyclerView.resources.displayMetrics.density
    private val scaledDensity = recyclerView.resources.displayMetrics.scaledDensity

    private val idleWidthPx = 3f * density
    private val activeWidthPx = 7f * density
    private val minThumbHeightPx = 36f * density
    private val rightMarginPx = 3f * density
    private val grabZoneWidthPx = 32f * density
    private val bubbleGapPx = 10f * density
    private val bubblePadHPx = 10f * density
    private val bubblePadVPx = 6f * density
    private val bubbleCornerPx = 10f * density
    private val strokeWidthPx = 1f * density

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = COLOR_IDLE
    }
    private val bubbleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = COLOR_BUBBLE_BG
    }
    private val bubbleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        color = COLOR_BUBBLE_STROKE
    }
    private val bubbleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BUBBLE_TEXT
        textSize = 11.5f * scaledDensity
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }

    private val thumbRect = RectF()
    private val bubbleRect = RectF()
    private val textMetrics = Paint.FontMetrics()
    private val labelBuilder = StringBuilder(24)

    private var isDragging = false
    private var isVisible = false
    private var currentAlpha = 0f
    private var fadeStartMs = 0L
    private var lastThumbTop = 0f
    private var lastThumbHeight = 0f
    private var lastMaxTop = 0f
    private var currentLabel: String = ""

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
            if (!isDragging && (dy != 0 || isScrollable(rv))) {
                showAndScheduleFade()
            }
        }
    }

    private val startFadeRunnable = Runnable {
        if (!isDragging) {
            fadeStartMs = SystemClock.uptimeMillis()
            recyclerView.removeCallbacks(fadeStepRunnable)
            recyclerView.postOnAnimation(fadeStepRunnable)
        }
    }

    private val fadeStepRunnable = object : Runnable {
        override fun run() {
            if (isDragging) return
            val elapsed = SystemClock.uptimeMillis() - fadeStartMs
            val t = (elapsed.toFloat() / FADE_DURATION_MS).coerceIn(0f, 1f)
            currentAlpha = 1f - t
            recyclerView.invalidate()
            if (t < 1f) {
                recyclerView.postOnAnimation(this)
            } else {
                isVisible = false
                currentAlpha = 0f
            }
        }
    }

    fun attach() {
        recyclerView.addItemDecoration(this)
        recyclerView.addOnItemTouchListener(this)
        recyclerView.addOnScrollListener(scrollListener)
    }

    fun detach() {
        recyclerView.removeCallbacks(startFadeRunnable)
        recyclerView.removeCallbacks(fadeStepRunnable)
        recyclerView.removeOnScrollListener(scrollListener)
        recyclerView.removeOnItemTouchListener(this)
        recyclerView.removeItemDecoration(this)
    }

    private fun isScrollable(rv: RecyclerView): Boolean {
        val range = rv.computeVerticalScrollRange()
        val extent = rv.computeVerticalScrollExtent()
        return extent > 0 && range > extent + extent / 8
    }

    private fun showAndScheduleFade() {
        recyclerView.removeCallbacks(startFadeRunnable)
        recyclerView.removeCallbacks(fadeStepRunnable)
        isVisible = true
        currentAlpha = 1f
        recyclerView.invalidate()
        if (!isDragging) {
            recyclerView.postDelayed(startFadeRunnable, IDLE_HIDE_DELAY_MS)
        }
    }

    private fun updateThumbGeometry(rv: RecyclerView): Boolean {
        val range = rv.computeVerticalScrollRange()
        val extent = rv.computeVerticalScrollExtent()
        if (extent <= 0 || range <= extent) return false

        val topInset = rv.paddingTop.toFloat()
        val bottomInset = rv.paddingBottom.toFloat()
        val trackHeight = (rv.height - topInset - bottomInset).coerceAtLeast(1f)

        val rawThumbHeight = (extent.toFloat() / range.toFloat()) * trackHeight
        val thumbHeight = rawThumbHeight.coerceIn(minThumbHeightPx, trackHeight * 0.65f)
        val maxOffset = (range - extent).coerceAtLeast(1).toFloat()
        val offset = rv.computeVerticalScrollOffset().toFloat().coerceIn(0f, maxOffset)
        val maxTop = (trackHeight - thumbHeight).coerceAtLeast(0f)
        val thumbTop = topInset + (offset / maxOffset) * maxTop

        lastThumbTop = thumbTop
        lastThumbHeight = thumbHeight
        lastMaxTop = maxTop
        return true
    }

    override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        if (!isVisible && !isDragging) return
        if (currentAlpha <= 0.01f && !isDragging) return
        if (!updateThumbGeometry(parent)) return

        val widthPx = if (isDragging) activeWidthPx else idleWidthPx
        val alphaFactor = if (isDragging) 1f else currentAlpha
        val thumbRight = parent.width - rightMarginPx
        val thumbLeft = thumbRight - widthPx
        val radius = widthPx * 0.5f

        thumbRect.set(thumbLeft, lastThumbTop, thumbRight, lastThumbTop + lastThumbHeight)
        thumbPaint.color = if (isDragging) COLOR_ACTIVE else COLOR_IDLE
        thumbPaint.alpha = (255 * alphaFactor).roundToInt().coerceIn(0, 255)
        c.drawRoundRect(thumbRect, radius, radius, thumbPaint)

        if (isDragging && currentLabel.isNotEmpty()) {
            bubbleTextPaint.getFontMetrics(textMetrics)
            val textWidth = bubbleTextPaint.measureText(currentLabel)
            val textHeight = textMetrics.descent - textMetrics.ascent
            val bubbleWidth = textWidth + bubblePadHPx * 2f
            val bubbleHeight = textHeight + bubblePadVPx * 2f

            val bubbleRight = thumbLeft - bubbleGapPx
            val bubbleLeft = bubbleRight - bubbleWidth
            val centerY = lastThumbTop + lastThumbHeight * 0.5f
            val minY = parent.paddingTop.toFloat()
            val maxY = (parent.height - parent.paddingBottom - bubbleHeight).coerceAtLeast(minY)
            val bubbleTop = (centerY - bubbleHeight * 0.5f).coerceIn(minY, maxY)

            bubbleRect.set(bubbleLeft, bubbleTop, bubbleRight, bubbleTop + bubbleHeight)
            c.drawRoundRect(bubbleRect, bubbleCornerPx, bubbleCornerPx, bubbleFillPaint)
            c.drawRoundRect(bubbleRect, bubbleCornerPx, bubbleCornerPx, bubbleStrokePaint)

            val baseline = bubbleTop + bubblePadVPx - textMetrics.ascent
            c.drawText(currentLabel, bubbleRect.centerX(), baseline, bubbleTextPaint)
        }
    }

    override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
        if (!isScrollable(rv)) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (e.x >= rv.width - grabZoneWidthPx) {
                    isDragging = true
                    rv.parent?.requestDisallowInterceptTouchEvent(true)
                    showAndScheduleFade()
                    scrollToTouchY(rv, e.y)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    scrollToTouchY(rv, e.y)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    endDrag(rv)
                    return true
                }
            }
        }
        return false
    }

    override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
        if (!isDragging) return
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> scrollToTouchY(rv, e.y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> endDrag(rv)
        }
    }

    override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit

    private fun endDrag(rv: RecyclerView) {
        isDragging = false
        currentLabel = ""
        rv.parent?.requestDisallowInterceptTouchEvent(false)
        rv.invalidate()
        rv.removeCallbacks(startFadeRunnable)
        rv.postDelayed(startFadeRunnable, IDLE_HIDE_DELAY_MS)
    }

    private fun scrollToTouchY(rv: RecyclerView, touchY: Float) {
        val adapter = rv.adapter ?: return
        val itemCount = adapter.itemCount
        if (itemCount <= 1) return

        val topInset = rv.paddingTop.toFloat()
        val bottomInset = rv.paddingBottom.toFloat()
        val trackHeight = (rv.height - topInset - bottomInset).coerceAtLeast(1f)
        val fraction = ((touchY - topInset) / trackHeight).coerceIn(0f, 1f)
        val targetPos = (fraction * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)

        val lm = rv.layoutManager as? LinearLayoutManager
        if (lm != null) {
            lm.scrollToPositionWithOffset(targetPos, 0)
        } else {
            rv.scrollToPosition(targetPos)
        }

        labelBuilder.setLength(0)
        labelBuilder.append(targetPos + 1)
        labelBuilder.append(" / ")
        labelBuilder.append(itemCount)
        currentLabel = labelBuilder.toString()
        rv.invalidate()
    }

    companion object {
        private const val COLOR_IDLE = 0xFF596372.toInt()
        private const val COLOR_ACTIVE = 0xFF91CFC8.toInt()
        private const val COLOR_BUBBLE_BG = 0xEE1E2633.toInt()
        private const val COLOR_BUBBLE_STROKE = 0xFF3A4659.toInt()
        private const val COLOR_BUBBLE_TEXT = 0xFFE8ECF4.toInt()
        private const val IDLE_HIDE_DELAY_MS = 1400L
        private const val FADE_DURATION_MS = 280L
    }
}
