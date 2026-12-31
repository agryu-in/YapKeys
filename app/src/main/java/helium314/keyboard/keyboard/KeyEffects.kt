// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What a pressed key shows. The names are stored. */
enum class KeyEffect { NONE, WEB, RIPPLE, GLOW, BORDER, SPARKS }

/** How a pressed key moves. The names are stored. */
enum class KeyMotion { NONE, SHRINK, TILT, BOUNCE }

/** Draws the effect and the motion of the keys that are pressed or were released just now. */
class KeyEffects(private val view: View) {
    private class Press(val start: Long, var end: Long = 0)
    private val presses = IdentityHashMap<Key, Press>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val area = RectF()
    private val animated = ValueAnimator.areAnimatorsEnabled()

    private val effect get() = Settings.getValues().mKeyEffect
    private val motion get() = if (animated) Settings.getValues().mKeyMotion else KeyMotion.NONE

    fun press(key: Key) {
        if (effect == KeyEffect.NONE && motion == KeyMotion.NONE) return
        presses[key] = Press(now())
        view.postInvalidateOnAnimation()
    }

    fun release(key: Key) {
        val press = presses[key] ?: return
        if (press.end == 0L) press.end = max(now(), press.start + MIN_SHOWN)
        view.postInvalidateOnAnimation()
    }

    fun clear() = presses.clear()

    /** Another layout has other keys. What fades out goes on at the same place, as after the first capital of a sentence. */
    fun moveTo(keyboard: Keyboard) {
        val fading = presses.filterValues { it.end != 0L }
        presses.clear()
        for ((old, press) in fading) keyboard.sortedKeys.firstOrNull { it.x == old.x && it.y == old.y && it.width == old.width }?.let { presses[it] = press }
    }

    /** to be called before and after drawing all keys, true if there is more to draw soon */
    fun next(): Boolean {
        val now = now()
        presses.values.removeAll { it.end != 0L && now > it.end + FADE }
        // a held key stands still when it has fully appeared
        return presses.values.any { it.end != 0L || now < it.start + GROW }
    }

    /** moves the [canvas] for this key, whose upper left corner is at 0, 0 */
    fun move(key: Key, canvas: Canvas) {
        val press = presses[key] ?: return
        val amount = amount(press)
        val x = key.drawWidth / 2f
        val y = key.height / 2f
        when (motion) {
            KeyMotion.NONE -> {}
            // a wide key loses as much at its sides as above and below
            KeyMotion.SHRINK -> canvas.scale(1 - 0.14f * amount * min(1f, y / x), 1 - 0.14f * amount, x, y)
            KeyMotion.TILT -> canvas.rotate((if (key.x / max(1, key.width) % 2 == 0) -7f else 7f) * amount, x, y)
            KeyMotion.BOUNCE -> canvas.translate(0f, key.height * 0.1f * (amount - bounce(press)))
        }
    }

    /** on the background of the key, under its letter */
    fun draw(key: Key, canvas: Canvas) {
        val effect = effect
        val press = presses[key] ?: return
        if (effect == KeyEffect.NONE) return
        val sv = Settings.getValues()
        val color = sv.mKeyEffectColor.takeIf { it != 0 } ?: sv.mColors.get(ColorType.ACTION_KEY_BACKGROUND)
        val grown = ((now() - press.start) / GROW.toFloat()).coerceIn(0f, 1f).let { if (animated) it else 1f }
        val visible = if (press.end == 0L) 1f else 1 - ((now() - press.end) / FADE.toFloat()).coerceIn(0f, 1f)
        area.set(0f, 0f, key.drawWidth.toFloat(), key.height.toFloat())
        val corner = sv.mKeyCorners.coerceAtMost(area.height() / 2)
        canvas.save()
        clip.rewind()
        clip.addRoundRect(area, corner, corner, Path.Direction.CW)
        canvas.clipPath(clip)
        paint.shader = null
        paint.color = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * visible).toInt())
        val radius = hypot(area.width(), area.height()) / 2
        when (effect) {
            KeyEffect.WEB -> drawWeb(canvas, radius * (0.35f + 0.65f * grown))
            KeyEffect.RIPPLE -> { paint.alpha = paint.alpha / 2; paint.style = Paint.Style.FILL; canvas.drawCircle(area.centerX(), area.centerY(), radius * grown, paint) }
            KeyEffect.GLOW -> {
                paint.style = Paint.Style.FILL
                paint.shader = RadialGradient(area.centerX(), area.centerY(), radius * (0.5f + 0.5f * grown), paint.color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawRect(area, paint)
            }
            KeyEffect.BORDER -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 5f * view.resources.displayMetrics.density * grown // half of it is outside of the key
                canvas.drawRoundRect(area, corner, corner, paint)
            }
            KeyEffect.SPARKS -> drawSparks(canvas, radius * 0.9f, grown)
            KeyEffect.NONE -> {}
        }
        canvas.restore()
    }

    private fun drawWeb(canvas: Canvas, radius: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, view.resources.displayMetrics.density * 0.9f)
        for (thread in 0 until THREADS) {
            val (x, y) = onCircle(thread, radius)
            canvas.drawLine(area.centerX(), area.centerY(), x, y, paint)
            for (ring in 1..RINGS) { // the rings hang a little between the threads
                val r = radius * ring / RINGS
                val (x1, y1) = onCircle(thread, r)
                val (x2, y2) = onCircle(thread + 1, r)
                val (xm, ym) = onCircle(thread + 0.5f, r * 0.8f)
                canvas.drawLine(x1, y1, xm, ym, paint)
                canvas.drawLine(xm, ym, x2, y2, paint)
            }
        }
    }

    private fun drawSparks(canvas: Canvas, radius: Float, grown: Float) {
        paint.style = Paint.Style.FILL
        val size = view.resources.displayMetrics.density * 2.4f
        for (i in 0 until THREADS) onCircle(i + 0.3f, radius * grown * (if (i % 2 == 0) 1f else 0.65f)).let { (x, y) -> canvas.drawCircle(x, y, size, paint) }
    }

    private fun onCircle(thread: Number, radius: Float): Pair<Float, Float> {
        val angle = 2 * PI * thread.toFloat() / THREADS + 0.2
        return area.centerX() + radius * cos(angle).toFloat() to area.centerY() + radius * sin(angle).toFloat()
    }

    /** 0 is a key at rest, 1 a key that is fully pressed */
    private fun amount(press: Press) =
        if (press.end == 0L) ((now() - press.start) / PUSH.toFloat()).coerceIn(0f, 1f)
        else 1 - ((now() - press.end) / BACK.toFloat()).coerceIn(0f, 1f)

    /** goes over its place and back after the release */
    private fun bounce(press: Press): Float {
        if (press.end == 0L) return 0f
        val t = ((now() - press.end) / FADE.toFloat()).coerceIn(0f, 1f)
        return sin(t * PI * 3).toFloat() * (1 - t) * 0.8f
    }

    private fun now() = System.nanoTime() / 1_000_000

    companion object {
        private const val THREADS = 9
        private const val RINGS = 3
        // milliseconds
        private const val PUSH = 50L
        private const val BACK = 130L
        private const val GROW = 160L
        private const val FADE = 320L
        /** also for a very short tap */
        private const val MIN_SHOWN = 110L
    }
}
