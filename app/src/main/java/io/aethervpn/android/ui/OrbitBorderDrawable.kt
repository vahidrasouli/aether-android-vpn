package io.aethervpn.android.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import io.aethervpn.android.R

internal interface OrbitAnimatorHandle {
    val isRunning: Boolean
    fun start()
    fun cancel()
}

/**
 * Pure Kotlin lifecycle controller for [OrbitBorderDrawable] so start/stop/no-leak
 * invariants are directly unit-testable on JVM without Android framework stubs.
 */
internal class OrbitAnimatorController(
    private val animatorFactory: (onAngleUpdate: (Float) -> Unit) -> OrbitAnimatorHandle,
    private val onInvalidate: () -> Unit
) {
    private var animatorHandle: OrbitAnimatorHandle? = null
    var currentAngle: Float = 0f
        private set
    private var active = false

    val isActive: Boolean
        get() = active

    val isRunning: Boolean
        get() = active && (animatorHandle?.isRunning == true)

    fun start() {
        if (active && animatorHandle?.isRunning == true) return
        active = true
        if (animatorHandle == null) {
            animatorHandle = animatorFactory { angle ->
                currentAngle = angle
                onInvalidate()
            }
        }
        animatorHandle?.start()
        onInvalidate()
    }

    fun stop() {
        active = false
        animatorHandle?.cancel()
        animatorHandle = null
        currentAngle = 0f
        onInvalidate()
    }
}

/**
 * Lightweight hairline glowing border orbit drawable (`1.5dp` rounded-rect stroke
 * with a rotating `SweepGradient` arc). Zero external dependencies.
 */
class OrbitBorderDrawable(
    private val strokeWidthPx: Float,
    private val cornerRadiusPx: Float,
    private val accentColor: Int
) : Drawable() {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        strokeCap = Paint.Cap.ROUND
    }

    private val rectF = RectF()
    private val shaderMatrix = Matrix()
    private var sweepShader: SweepGradient? = null

    private val controller = OrbitAnimatorController(
        animatorFactory = { onAngleUpdate ->
            val anim = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = ORBIT_DURATION_MS
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { va ->
                    onAngleUpdate(va.animatedValue as Float)
                }
            }
            object : OrbitAnimatorHandle {
                override val isRunning: Boolean get() = anim.isRunning
                override fun start() = anim.start()
                override fun cancel() = anim.cancel()
            }
        },
        onInvalidate = { invalidateSelf() }
    )

    val isRunning: Boolean
        get() = controller.isRunning

    fun start() = controller.start()

    fun stop() = controller.stop()

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val halfStroke = strokeWidthPx / 2f
        rectF.set(
            bounds.left + halfStroke,
            bounds.top + halfStroke,
            bounds.right - halfStroke,
            bounds.bottom - halfStroke
        )
        if (bounds.width() > 0 && bounds.height() > 0) {
            val brightGlow = blendToWhite(accentColor, 0.55f)
            val softGlow = withAlpha(accentColor, 180)
            sweepShader = SweepGradient(
                bounds.exactCenterX(),
                bounds.exactCenterY(),
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    softGlow,
                    brightGlow,
                    accentColor,
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.62f, 0.78f, 0.88f, 0.95f, 1.0f)
            )
            strokePaint.shader = sweepShader
        } else {
            sweepShader = null
            strokePaint.shader = null
        }
    }

    override fun draw(canvas: Canvas) {
        if (!controller.isActive) return
        val shader = sweepShader ?: return
        if (rectF.width() <= 0f || rectF.height() <= 0f) return

        shaderMatrix.setRotate(controller.currentAngle, bounds.exactCenterX(), bounds.exactCenterY())
        shader.setLocalMatrix(shaderMatrix)

        val insetRadius = (cornerRadiusPx - strokeWidthPx / 2f).coerceAtLeast(0f)
        canvas.drawRoundRect(rectF, insetRadius, insetRadius, strokePaint)
    }

    override fun setAlpha(alpha: Int) {
        strokePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        strokePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        private const val ORBIT_DURATION_MS = 1500L

        fun forButton(context: Context): OrbitBorderDrawable {
            val density = context.resources.displayMetrics.density
            return OrbitBorderDrawable(
                strokeWidthPx = 1.5f * density,
                cornerRadiusPx = 14f * density,
                accentColor = ContextCompat.getColor(context, R.color.accent_primary)
            )
        }

        private fun withAlpha(color: Int, alpha: Int): Int =
            Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

        private fun blendToWhite(color: Int, ratio: Float): Int {
            val r = (Color.red(color) + (255 - Color.red(color)) * ratio).toInt().coerceIn(0, 255)
            val g = (Color.green(color) + (255 - Color.green(color)) * ratio).toInt().coerceIn(0, 255)
            val b = (Color.blue(color) + (255 - Color.blue(color)) * ratio).toInt().coerceIn(0, 255)
            return Color.argb(255, r, g, b)
        }
    }
}
