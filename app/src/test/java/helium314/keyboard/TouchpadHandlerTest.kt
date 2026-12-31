// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TouchpadHandlerTest {
    private fun edge(x: Int, y: Int, ignoreBottom: Boolean) = TouchpadHandler.edgeDirection(x, y, 1000, 500, ignoreBottom)

    @Test fun `every edge scrolls in its direction`() {
        assertEquals(TouchpadHandler.DIRECTION_UP, edge(500, 10, false))
        assertEquals(TouchpadHandler.DIRECTION_DOWN, edge(500, 490, false))
        assertEquals(TouchpadHandler.DIRECTION_LEFT, edge(10, 250, false))
        assertEquals(TouchpadHandler.DIRECTION_RIGHT, edge(990, 250, false))
        assertEquals(0, edge(500, 250, false))
    }

    @Test fun `the cursor moves as soon as the swipe has started`() {
        val field = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
        val before = field.get(Settings.getInstance())
        field.set(Settings.getInstance(), Mockito.mock(SettingsValues::class.java)) // sensitivity 0: 70 px a step
        val listener = Mockito.mock(KeyboardActionListener::class.java)
        val handler = TouchpadHandler()
        try {
            TouchpadHandler.activateTouchpadMode()
            handler.enableTouchpadMove(500, 480, listener)
            Mockito.verify(listener).onCustomRequest(KeyboardActionListener.CustomAction.TOUCHPAD_ON) // fades the keys
            handler.enableTouchpadMove(540, 480, listener)
            Mockito.verify(listener).onCodeInput(KeyCode.ARROW_RIGHT, -1, -1, false)
        } finally {
            handler.disableTouchpadMode()
            field.set(Settings.getInstance(), before)
        }
    }

    @Test fun `a sideways swipe on the space bar does not scroll down`() {
        assertEquals(0, edge(500, 490, true))
        assertEquals(TouchpadHandler.DIRECTION_RIGHT, edge(990, 490, true))
    }
}
