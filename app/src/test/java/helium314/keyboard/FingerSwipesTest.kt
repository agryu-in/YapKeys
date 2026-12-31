// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.ACTION_CANCEL
import android.view.MotionEvent.ACTION_DOWN
import android.view.MotionEvent.ACTION_MOVE
import android.view.MotionEvent.ACTION_POINTER_DOWN
import android.view.MotionEvent.ACTION_POINTER_UP
import android.view.MotionEvent.ACTION_UP
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.FingerSwipes
import helium314.keyboard.keyboard.SwipeCommand
import helium314.keyboard.keyboard.SwipeDirection
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class FingerSwipesTest {
    private class Finger(val id: Int, val x: Float, val y: Float)

    /** all touches, and those that reached the keys, directly or replayed */
    private val sent = mutableListOf<String>()
    private val keys = mutableListOf<String>()
    private val found = mutableListOf<Pair<Int, SwipeDirection>>()
    private val swipes = FingerSwipes(100f, { keys.add(it.text()) }, { fingers, direction -> found.add(fingers to direction) })

    private fun MotionEvent.text() = "$eventTime ${MotionEvent.actionToString(action)} " +
        (0 until pointerCount).joinToString { "${getPointerId(it)}:${getX(it)},${getY(it)}" }

    /** [time] is in ms after the first finger, [index] is the finger that lands or lifts */
    private fun touch(time: Long, action: Int, vararg fingers: Finger, index: Int = 0, enabled: Boolean = true) {
        val properties = fingers.map { finger -> MotionEvent.PointerProperties().apply { id = finger.id; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = fingers.map { finger -> MotionEvent.PointerCoords().apply { x = finger.x; y = finger.y; pressure = 1f; size = 1f } }
        val event = MotionEvent.obtain(START, START + time, action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), fingers.size,
            properties.toTypedArray(), coords.toTypedArray(), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        sent.add(event.text())
        if (!swipes.onTouch(event, enabled)) keys.add(event.text())
        event.recycle()
    }

    private fun pause(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun twoFingersLand(second: Long = 50, enabled: Boolean = true) {
        touch(0, ACTION_DOWN, Finger(0, 300f, 300f), enabled = enabled)
        touch(second, ACTION_POINTER_DOWN, Finger(0, 300f, 300f), Finger(1, 600f, 300f), index = 1, enabled = enabled)
    }

    private fun twoFingersMove(time: Long, dx: Float, dy: Float, enabled: Boolean = true) =
        touch(time, ACTION_MOVE, Finger(0, 300f + dx, 300f + dy), Finger(1, 600f + dx, 300f + dy), enabled = enabled)

    @Test fun `a direction needs enough distance and must be clear`() {
        fun direction(dx: Float, dy: Float) = FingerSwipes.directionOf(dx, dy, 100f)
        assertEquals(SwipeDirection.RIGHT, direction(101f, 0f))
        assertEquals(SwipeDirection.LEFT, direction(-300f, 190f))
        assertEquals(SwipeDirection.DOWN, direction(-60f, 101f))
        assertEquals(SwipeDirection.UP, direction(0f, -101f))
        assertNull(direction(100f, 0f))
        assertNull(direction(200f, 200f))
        assertNull(direction(-300f, 210f))
    }

    @Test fun `two fingers moving the same way are one swipe that never reaches the keys`() {
        for ((direction, move) in mapOf(SwipeDirection.LEFT to (-150f to 0f), SwipeDirection.RIGHT to (150f to 0f), SwipeDirection.UP to (0f to -150f), SwipeDirection.DOWN to (0f to 150f))) {
            sent.clear(); keys.clear(); found.clear()
            twoFingersLand()
            twoFingersMove(80, move.first / 3, move.second / 3)
            assertEquals(emptyList(), found)
            twoFingersMove(110, move.first, move.second)
            twoFingersMove(130, move.first * 2, move.second * 2)
            touch(140, ACTION_POINTER_UP, Finger(0, 0f, 0f), Finger(1, 0f, 0f), index = 1)
            touch(150, ACTION_UP, Finger(0, 0f, 0f))
            pause(1000)
            assertEquals(listOf(2 to direction), found)
            assertEquals(sent.take(1), keys) // the first finger, before anyone could know
        }
    }

    @Test fun `three fingers are a swipe of three`() {
        twoFingersLand()
        touch(70, ACTION_POINTER_DOWN, Finger(0, 300f, 300f), Finger(1, 600f, 300f), Finger(2, 900f, 300f), index = 2)
        touch(100, ACTION_MOVE, Finger(0, 300f, 100f), Finger(1, 600f, 100f), Finger(2, 900f, 290f))
        assertEquals(emptyList(), found) // one of them is still on its key
        touch(120, ACTION_MOVE, Finger(0, 300f, 90f), Finger(1, 600f, 90f), Finger(2, 900f, 90f))
        assertEquals(listOf(3 to SwipeDirection.UP), found)
        assertEquals(sent.take(1), keys)
    }

    @Test fun `fast typing with two thumbs reaches the keys completely and in order`() {
        twoFingersLand()
        twoFingersMove(60, 3f, 2f)
        assertEquals(sent.take(1), keys)
        touch(90, ACTION_POINTER_UP, Finger(0, 303f, 302f), Finger(1, 603f, 302f), index = 0)
        assertEquals(sent, keys)
        touch(120, ACTION_MOVE, Finger(1, 604f, 302f))
        touch(130, ACTION_UP, Finger(1, 604f, 302f))
        pause(1000)
        assertEquals(sent, keys)
        assertEquals(emptyList(), found)
    }

    @Test fun `a second finger that lands late is never held back`() {
        twoFingersLand(second = 141)
        assertEquals(sent, keys)
        twoFingersMove(200, 200f, 0f)
        assertEquals(sent, keys)
        assertEquals(emptyList(), found)
    }

    @Test fun `fingers moving in different directions are typing`() {
        twoFingersLand()
        touch(100, ACTION_MOVE, Finger(0, 100f, 300f), Finger(1, 800f, 300f))
        touch(120, ACTION_MOVE, Finger(0, 50f, 300f), Finger(1, 850f, 300f))
        pause(260)
        assertEquals(emptyList(), found)
        assertEquals(sent, keys)
    }

    @Test fun `resting fingers are typing after a moment, and stay that`() {
        twoFingersLand()
        pause(250)
        assertEquals(sent.take(1), keys)
        pause(10)
        assertEquals(sent, keys)
        twoFingersMove(400, 200f, 0f)
        pause(1000)
        assertEquals(sent, keys)
        assertEquals(emptyList(), found)
    }

    @Test fun `a cancelled touch is cancelled for the keys too`() {
        twoFingersLand()
        touch(80, ACTION_CANCEL, Finger(0, 300f, 300f), Finger(1, 600f, 300f))
        assertEquals(sent, keys)
    }

    @Test fun `turned off, everything goes to the keys at once`() {
        twoFingersLand(enabled = false)
        twoFingersMove(100, 200f, 0f, enabled = false)
        assertEquals(sent, keys)
        assertEquals(emptyList(), found)
    }

    @Test fun `after a reset the held touches are gone and the next swipe works`() {
        twoFingersLand()
        swipes.reset()
        pause(1000)
        assertEquals(sent.take(1), keys)
        twoFingersLand()
        twoFingersMove(100, 0f, 200f)
        assertEquals(listOf(2 to SwipeDirection.DOWN), found)
    }

    @Test fun `typing works again after a swipe`() {
        twoFingersLand()
        twoFingersMove(100, 200f, 0f)
        touch(120, ACTION_POINTER_UP, Finger(0, 500f, 300f), Finger(1, 800f, 300f), index = 1)
        touch(130, ACTION_UP, Finger(0, 500f, 300f))
        sent.clear(); keys.clear()
        touch(0, ACTION_DOWN, Finger(0, 300f, 300f))
        touch(40, ACTION_UP, Finger(0, 300f, 300f))
        assertEquals(sent, keys)
    }

    @Test fun `a stored command that does not exist any more does nothing`() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().prefs()
        val key = FingerSwipes.prefKey(2, SwipeDirection.UP)
        prefs.edit { putString(key, "GONE") }
        assertEquals(SwipeCommand.NONE, FingerSwipes.command(prefs, 2, SwipeDirection.UP))
        prefs.edit { remove(key) }
        assertEquals(SwipeCommand.COPY_ALL, FingerSwipes.command(prefs, 2, SwipeDirection.UP))
    }

    private companion object {
        const val START = 10_000L
    }
}
