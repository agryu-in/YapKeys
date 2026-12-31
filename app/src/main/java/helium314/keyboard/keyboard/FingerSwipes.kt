// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import kotlin.math.abs

/** What a swipe with several fingers can do. The names are stored. */
enum class SwipeCommand(val title: Int, val code: Int = KeyCode.UNSPECIFIED) {
    NONE(R.string.action_none),
    UNDO(R.string.undo, KeyCode.UNDO), REDO(R.string.redo, KeyCode.REDO),
    SELECT_ALL(R.string.select_all, KeyCode.CLIPBOARD_SELECT_ALL),
    COPY(R.string.copy, KeyCode.CLIPBOARD_COPY), COPY_ALL(R.string.swipe_copy_all, KeyCode.CLIPBOARD_COPY_ALL),
    CUT(R.string.cut, KeyCode.CLIPBOARD_CUT), PASTE(R.string.paste, KeyCode.CLIPBOARD_PASTE),
    LANGUAGE(R.string.switch_language, KeyCode.LANGUAGE_SWITCH),
    VOICE(R.string.voice_settings, KeyCode.VOICE_INPUT), FLOATING(R.string.swipe_popup, KeyCode.TOGGLE_FLOATING_WINDOW),
    CLIPBOARD(R.string.settings_category_clipboard_history, KeyCode.CLIPBOARD), EMOJI(R.string.emoji, KeyCode.EMOJI), HIDE(R.string.space_swipe_hide_keyboard_entry, KeyCode.IME_HIDE_UI),
}

enum class SwipeDirection { UP, DOWN, LEFT, RIGHT }

/**
 * Finds swipes with two or three fingers. When a second finger lands right after the first one, the touches are held back until it is clear
 * whether it is a swipe or fast typing. In the second case the keyboard gets them as if nothing had happened.
 */
class FingerSwipes(private val distance: Float, private val replay: (MotionEvent) -> Unit, private val onSwipe: (fingers: Int, SwipeDirection) -> Unit) {
    /** how many fingers have commands, others wait for one more finger or are typing */
    var accepts: (fingers: Int) -> Boolean = { true }
    private enum class State { ONE, WAITING, TYPING, SWIPED }
    private var state = State.TYPING
    private val held = ArrayList<MotionEvent>()
    private val starts = HashMap<Int, Pair<Float, Float>>()
    private val handler = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { if (state == State.WAITING) typing() }

    /** true if the event is not for the keys */
    fun onTouch(event: MotionEvent, enabled: Boolean): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                reset()
                state = if (enabled) State.ONE else State.TYPING
                remember(event)
                return false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (state == State.ONE) {
                    if (event.eventTime - event.downTime > TOGETHER_MS) state = State.TYPING
                    else { state = State.WAITING; handler.postDelayed(giveUp, DECIDE_MS) }
                }
                if (state == State.WAITING) remember(event)
            }
        }
        if (state == State.SWIPED) return true
        if (state != State.WAITING) return false
        held += MotionEvent.obtain(event)
        when (event.actionMasked) {
            // a quick swipe may only be long enough when the first finger lifts
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val direction = if (accepts(event.pointerCount)) direction(event) else null
                if (direction != null) {
                    forget()
                    state = State.SWIPED
                    onSwipe(event.pointerCount, direction)
                } else if (event.actionMasked != MotionEvent.ACTION_MOVE) typing()
            }
            MotionEvent.ACTION_CANCEL -> typing()
        }
        return true
    }

    /** the rest of a finished swipe stays away from the keys */
    fun reset() {
        forget()
        starts.clear()
        if (state != State.SWIPED) state = State.TYPING
    }

    private fun remember(event: MotionEvent) = event.actionIndex.let { starts[event.getPointerId(it)] = event.getX(it) to event.getY(it) }

    private fun forget() {
        handler.removeCallbacks(giveUp)
        held.forEach { it.recycle() }
        held.clear()
    }

    private fun typing() {
        handler.removeCallbacks(giveUp)
        state = State.TYPING
        val events = held.toList()
        held.clear()
        events.forEach { replay(it); it.recycle() }
    }

    /** the one direction in which all fingers have moved far enough */
    private fun direction(event: MotionEvent): SwipeDirection? {
        val directions = (0 until event.pointerCount).map { index ->
            val (startX, startY) = starts[event.getPointerId(index)] ?: return null
            directionOf(event.getX(index) - startX, event.getY(index) - startY, distance) ?: return null
        }
        return directions.toSet().singleOrNull()
    }

    companion object {
        /** the fingers of a swipe land within this time */
        private const val TOGETHER_MS = 140L
        private const val DECIDE_MS = 260L

        fun directionOf(dx: Float, dy: Float, distance: Float): SwipeDirection? = when {
            abs(dx) > distance && abs(dx) > 1.5f * abs(dy) -> if (dx > 0) SwipeDirection.RIGHT else SwipeDirection.LEFT
            abs(dy) > distance && abs(dy) > 1.5f * abs(dx) -> if (dy > 0) SwipeDirection.DOWN else SwipeDirection.UP
            else -> null
        }

        fun prefKey(fingers: Int, direction: SwipeDirection) = "${Settings.PREF_FINGER_SWIPE_PREFIX}${fingers}_${direction.name}"

        fun default(fingers: Int, direction: SwipeDirection) = when (fingers to direction) {
            2 to SwipeDirection.LEFT -> SwipeCommand.UNDO
            2 to SwipeDirection.RIGHT -> SwipeCommand.REDO
            2 to SwipeDirection.UP -> SwipeCommand.COPY_ALL
            2 to SwipeDirection.DOWN -> SwipeCommand.PASTE
            3 to SwipeDirection.UP -> SwipeCommand.VOICE
            3 to SwipeDirection.DOWN -> SwipeCommand.HIDE
            3 to SwipeDirection.LEFT -> SwipeCommand.FLOATING
            else -> SwipeCommand.EMOJI
        }

        fun command(prefs: SharedPreferences, fingers: Int, direction: SwipeDirection): SwipeCommand {
            val name = prefs.getString(prefKey(fingers, direction), null) ?: return default(fingers, direction)
            return SwipeCommand.entries.firstOrNull { it.name == name } ?: SwipeCommand.NONE
        }
    }
}
