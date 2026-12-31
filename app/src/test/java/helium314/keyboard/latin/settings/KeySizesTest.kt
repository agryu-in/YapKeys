// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals

class KeySizesTest {
    @Test fun `rows and gaps add up to the keyboard`() {
        assertEquals(5 * 45f + 4 * 6f, KeySizes.keyboardHeight(45f, 6f, 5, 0f), 0.01f)
    }

    @Test fun `key height survives the way there and back`() {
        for (rows in 4..5) for (key in 24..64) for (gap in 2..12) {
            val keyboard = KeySizes.keyboardHeight(key.toFloat(), gap.toFloat(), rows, 0.05f)
            assertEquals(key.toFloat(), KeySizes.keyHeight(keyboard, gap.toFloat(), rows, 0.05f), 0.01f)
        }
    }

    @Test fun `letters are drawn in the chosen size at any keyboard height`() {
        for (heightScale in listOf(0.5f, 1f, 1.4f)) {
            val drawn = 45f / sqrt(heightScale) * 0.5f * KeySizes.letterScale(20f, 45f, heightScale, 0.5f)
            assertEquals(20f, drawn, 0.01f)
        }
    }

    @Test fun `letters stay inside small keys`() {
        assertEquals(0.6f * 24f, 24f * 0.5f * KeySizes.letterScale(26f, 24f, 1f, 0.5f), 0.01f)
        assertEquals(1f, KeySizes.letterScale(20f, 0f, 1f, 0.5f))
    }

    @Test fun `a closing screen without a size does not make a keyboard without a size`() {
        assertEquals(500f, KeySizes.atMost(500f, 0f))
        assertEquals(300f, KeySizes.atMost(500f, 300f))
    }
}
