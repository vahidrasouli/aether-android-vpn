package io.aethervpn.android

import io.aethervpn.android.ui.OrbitAnimatorController
import io.aethervpn.android.ui.OrbitAnimatorHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitBorderDrawableTest {

    @Test
    fun startAndStopManageAnimatorWithoutLeaking() {
        var createCount = 0
        var startCount = 0
        var cancelCount = 0
        var invalidateCount = 0
        var angleCallback: ((Float) -> Unit)? = null

        val controller = OrbitAnimatorController(
            animatorFactory = { onAngleUpdate ->
                createCount++
                angleCallback = onAngleUpdate
                object : OrbitAnimatorHandle {
                    override var isRunning: Boolean = false
                    override fun start() {
                        isRunning = true
                        startCount++
                    }
                    override fun cancel() {
                        isRunning = false
                        cancelCount++
                    }
                }
            },
            onInvalidate = { invalidateCount++ }
        )

        assertFalse(controller.isRunning)
        assertFalse(controller.isActive)

        // First start creates and starts exactly one animator
        controller.start()
        assertTrue(controller.isRunning)
        assertTrue(controller.isActive)
        assertEquals(1, createCount)
        assertEquals(1, startCount)
        assertEquals(0, cancelCount)

        // Repeated start while running does not leak or recreate animator
        controller.start()
        assertEquals(1, createCount)
        assertEquals(1, startCount)

        // Angle updates trigger invalidation
        angleCallback?.invoke(135f)
        assertEquals(135f, controller.currentAngle, 0.01f)
        assertTrue(invalidateCount >= 2)

        // Stop cancels immediately and resets angle
        controller.stop()
        assertFalse(controller.isRunning)
        assertFalse(controller.isActive)
        assertEquals(1, cancelCount)
        assertEquals(0f, controller.currentAngle, 0.01f)

        // Restarting after stop creates a fresh animator cleanly
        controller.start()
        assertTrue(controller.isRunning)
        assertEquals(2, createCount)
        assertEquals(2, startCount)

        controller.stop()
        assertFalse(controller.isRunning)
        assertEquals(2, cancelCount)
    }
}
