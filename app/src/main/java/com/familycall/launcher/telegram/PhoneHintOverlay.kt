package com.familycall.launcher.telegram

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import com.familycall.launcher.R

/**
 * A picture-only hint shown over Telegram: a huge phone icon and an arrow towards the top right
 * corner, where Telegram's own phone icon is. It sits in the lower part of the screen, never
 * covers Telegram's button and never taps anything. Needs the optional "Display over other apps"
 * permission.
 */
class PhoneHintOverlay(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var shown: View? = null
    private val hideLater = Runnable { hide() }

    fun canShow(): Boolean = Settings.canDrawOverlays(context)

    fun show() {
        hide()
        if (!canShow()) return
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = GradientDrawable().apply {
                setColor(Color.rgb(11, 143, 60))
                cornerRadius = dp(32).toFloat()
            }
            addView(icon(R.drawable.ic_call), LinearLayout.LayoutParams(dp(130), dp(130)))
            addView(icon(R.drawable.ic_arrow_up_right), LinearLayout.LayoutParams(dp(130), dp(130)))
            contentDescription = context.getString(R.string.tap_phone_icon)
            setOnClickListener { hide() }
        }
        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        try {
            windows.addView(panel, params)
            shown = panel
            handler.postDelayed(hideLater, VISIBLE_MS)
        } catch (_: RuntimeException) {
            // The permission can be withdrawn at any moment. Telegram is open anyway.
        }
    }

    fun hide() {
        handler.removeCallbacks(hideLater)
        shown?.let { view ->
            try {
                windows.removeView(view)
            } catch (_: IllegalArgumentException) {
                // Already gone.
            }
        }
        shown = null
    }

    private fun icon(resource: Int) = ImageView(context).apply {
        setImageResource(resource)
        setColorFilter(Color.WHITE)
    }

    private companion object {
        const val VISIBLE_MS = 8_000L
    }
}
