// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import helium314.keyboard.latin.utils.Log
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.design.PaintState
import helium314.keyboard.settings.design.isSelected
import helium314.keyboard.settings.design.pick

/** what is typed on a [TryKeyboardView], kept while the view is made again for a new look */
class TryKeyboardState(var element: KeyboardElement = KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED, val onText: (String) -> Unit, val onDelete: () -> Unit,
    /** keys that need the real keyboard, such as the microphone and emojis */
    val onOther: () -> Unit)

/** A keyboard inside a screen of the settings. It types letters and symbols, so that a look can be tried while it is being changed. With [paint], a tap selects a key to color instead. */
@SuppressLint("ViewConstructor")
class TryKeyboardView(context: Context, private val layouts: KeyboardLayoutSet, private val state: TryKeyboardState,
    private val paint: PaintState? = null) : KeyboardView(context, null) {
    private var pressed: Key? = null
    private var pointer = 0 // the finger that pressed it
    private val held = Runnable { onHeld() }
    // keys are also selected by the controls outside of this view
    private val selection = SnapshotStateObserver { post(it) }
    private val onSelection: (TryKeyboardView) -> Unit = { it.invalidate() }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ring = RectF()

    init {
        fitsSystemWindows = false
        show(state.element)
    }

    private fun show(element: KeyboardElement) {
        val keyboard = try {
            layouts.getKeyboard(element)
        } catch (e: KeyboardLayoutSet.Companion.KeyboardLayoutSetException) {
            if (keyboard == null) throw e // there is nothing to show at all
            Log.w("TryKeyboardView", "broken layout for $element", e.cause)
            return
        }
        state.element = element
        setKeyboard(keyboard)
    }

    @SuppressLint("ClickableViewAccessibility") // screen readers use the real keyboard
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                pointer = event.getPointerId(0)
                press(keyAt(event.x.toInt(), event.y.toInt()))
            }
            // the next finger comes down before the last one is up when typing fast
            MotionEvent.ACTION_POINTER_DOWN -> {
                pressed?.let { release(); type(it) }
                press(keyAt(event.getX(event.actionIndex).toInt(), event.getY(event.actionIndex).toInt()))
                pointer = event.getPointerId(event.actionIndex)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(event.actionIndex) == pointer) pressed?.let { release(); type(it) }
            MotionEvent.ACTION_CANCEL -> release()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val paint = paint ?: return
        selection.observeReads(this, onSelection) {
            keyboard?.sortedKeys?.forEach { if (!it.isSpacer && paint.isSelected(it)) drawRing(it, canvas) }
        }
    }

    /** white on black, to be seen on any color */
    private fun drawRing(key: Key, canvas: Canvas) {
        val dp = resources.displayMetrics.density
        val x = (key.drawX + paddingLeft).toFloat()
        val y = (key.y + paddingTop).toFloat()
        ring.set(x, y, x + key.drawWidth, y + key.height)
        val corner = (Settings.getValues().mKeyCorners.coerceAtMost(ring.height() / 2) - 2 * dp).coerceAtLeast(0f)
        ring.inset(2 * dp, 2 * dp)
        for ((color, width) in RING) {
            ringPaint.color = color
            ringPaint.strokeWidth = width * dp
            canvas.drawRoundRect(ring, corner, corner, ringPaint)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        selection.start()
    }

    override fun onDetachedFromWindow() {
        selection.stop()
        selection.clear()
        removeCallbacks(held)
        super.onDetachedFromWindow()
    }

    private fun keyAt(x: Int, y: Int): Key? = keyboard?.sortedKeys?.filterNot { it.isSpacer }?.minByOrNull { it.squaredDistanceToEdge(x, y) }

    private fun press(key: Key?) {
        pressed = key ?: return
        key.onPressed()
        mKeyEffects.press(key)
        invalidateKey(key)
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (paint == null) postDelayed(held, Settings.getValues().mKeyLongpressTimeout.toLong())
    }

    private fun release() {
        removeCallbacks(held)
        pressed?.let { it.onReleased(); mKeyEffects.release(it); invalidateKey(it) }
        pressed = null
    }

    /** holding delete repeats it, holding another key types its hint */
    private fun onHeld() {
        val key = pressed ?: return
        if (key.code == KeyCode.DELETE) {
            state.onDelete()
            postDelayed(held, REPEAT_MS)
        } else key.hintLabel?.let {
            release()
            typeText(it)
        }
    }

    private fun type(key: Key) {
        if (paint != null) return paint.pick(key)
        when (val code = key.code) {
            KeyCode.SHIFT -> show(when (state.element) {
                KeyboardElement.ALPHABET -> KeyboardElement.ALPHABET_MANUAL_SHIFTED
                KeyboardElement.SYMBOLS -> KeyboardElement.SYMBOLS_SHIFTED
                KeyboardElement.SYMBOLS_SHIFTED -> KeyboardElement.SYMBOLS
                else -> KeyboardElement.ALPHABET
            })
            KeyCode.SYMBOL_ALPHA, KeyCode.SYMBOL, KeyCode.ALPHA -> show(if (state.element.isAlphabet) KeyboardElement.SYMBOLS else KeyboardElement.ALPHABET)
            KeyCode.DELETE -> state.onDelete()
            Constants.CODE_ENTER -> typeText("\n")
            else -> {
                val text = if (code > 0) StringUtils.newSingleCodePointString(code) else key.outputText
                if (text != null) typeText(text) else state.onOther()
            }
        }
    }

    private fun typeText(text: String) {
        state.onText(text)
        if (state.element == KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED || state.element == KeyboardElement.ALPHABET_MANUAL_SHIFTED)
            show(KeyboardElement.ALPHABET)
    }

    private companion object {
        const val REPEAT_MS = 60L
        val RING = listOf(Color.BLACK to 4f, Color.WHITE to 2f)
    }
}
