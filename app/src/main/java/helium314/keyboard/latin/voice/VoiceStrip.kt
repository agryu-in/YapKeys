// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

/** Covers the suggestion strip while the user dictates: cancel, status, loudness, done. */
@SuppressLint("ViewConstructor")
class VoiceStrip(context: Context, onCancel: () -> Unit, onDone: () -> Unit) : LinearLayout(context) {
    private val colors = Settings.getValues().mColors
    private val done = button(R.drawable.sym_keyboard_done_rounded, R.string.voice_done, onDone)
    private val level = LevelView(context, colors.get(ColorType.KEY_TEXT))
    private val status = TextView(context).apply {
        setTextColor(colors.get(ColorType.KEY_TEXT))
        maxLines = 1
        gravity = Gravity.CENTER
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true // touches must not reach the suggestions below
        keepScreenOn = true
        colors.setBackground(this, ColorType.STRIP_BACKGROUND)
        addView(button(R.drawable.ic_close, R.string.voice_cancel, onCancel))
        addView(status, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(level, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(done)
    }

    fun setStatus(text: Int, recording: Boolean) {
        status.setText(text)
        level.visibility = if (recording) VISIBLE else GONE
        done.visibility = if (recording) VISIBLE else INVISIBLE
    }

    fun setLevel(peak: Float) = level.add(peak)

    private fun button(icon: Int, description: Int, onClick: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon)
        colors.setColor(this, ColorType.TOOL_BAR_KEY)
        background = null
        contentDescription = context.getString(description)
        minimumWidth = (48 * resources.displayMetrics.density).toInt()
        setOnClickListener { onClick() }
    }

    private class LevelView(context: Context, color: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeCap = Paint.Cap.ROUND }
        private val peaks = FloatArray(BARS)
        private var next = 0

        fun add(peak: Float) {
            peaks[next] = peak
            next = (next + 1) % BARS
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val gap = width / BARS.toFloat()
            paint.strokeWidth = gap / 2
            for (i in 0 until BARS) {
                val peak = peaks[(next + i) % BARS].coerceIn(0f, 1f)
                val half = height * 0.3f * kotlin.math.sqrt(peak) + 1
                val x = gap * (i + 0.5f)
                canvas.drawLine(x, height / 2f - half, x, height / 2f + half, paint)
            }
        }
    }

    companion object { private const val BARS = 24 }
}
