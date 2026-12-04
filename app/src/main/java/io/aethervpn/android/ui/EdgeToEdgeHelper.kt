package io.aethervpn.android.ui

import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Shared edge-to-edge WindowInsets helper so every Activity fits cleanly across
 * compact and tall screens without status bar or navigation bar overlap.
 */
object EdgeToEdgeHelper {

    fun apply(
        activity: AppCompatActivity,
        rootView: View,
        topBarView: View,
        bottomContentView: View
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val initialTopPadding = topBarView.paddingTop
        val initialBottomPadding = bottomContentView.paddingBottom
        val initialLeftPadding = rootView.paddingLeft
        val initialRightPadding = rootView.paddingRight

        if (bottomContentView is ViewGroup) {
            bottomContentView.clipToPadding = false
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val topBars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val bottomBars = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
            )
            rootView.updatePadding(
                left = initialLeftPadding + topBars.left,
                right = initialRightPadding + topBars.right
            )
            topBarView.updatePadding(top = initialTopPadding + topBars.top)
            bottomContentView.updatePadding(bottom = initialBottomPadding + bottomBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)
    }
}
