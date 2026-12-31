// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PickedColorTest {
    private val blue = 0xFF2A6BF2.toInt()

    @Test fun `a color survives the way there and back`() {
        listOf(blue, 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0x80E5322D.toInt(), 0x00123456).forEach {
            val back = PickedColor.of(it).argb
            for (shift in listOf(0, 8, 16, 24)) assertEquals((it ushr shift and 0xFF).toFloat(), (back ushr shift and 0xFF).toFloat(), 1f, "%08X".format(it))
        }
    }

    @Test fun `hue and saturation are kept in grey and black`() {
        val picked = PickedColor.of(blue)
        assertEquals(picked.hue, picked.follow(0xFF808080.toInt()).hue)
        assertEquals(picked.saturation, picked.follow(0xFF000000.toInt()).saturation)
    }

    @Test fun `codes are read with and without opacity`() {
        assertEquals(blue, readColorCode("#2a6bf2"))
        assertEquals(0x802A6BF2.toInt(), readColorCode("802A6BF2"))
        listOf("", "12345", "GG0000", "-12345", "1234567").forEach { assertNull(readColorCode(it), it) }
        assertEquals("2A6BF2", colorCode(blue))
        assertEquals("802A6BF2", colorCode(0x802A6BF2.toInt()))
    }

    @Test fun `the grid has different opaque shades, each column from light to dark`() {
        val all = SHADES.flatMap { it.second }
        assertEquals(77, all.toSet().size)
        assertTrue(all.all { it ushr 24 == 0xFF })
        SHADES.forEach { (_, shades) ->
            val light = shades.map { androidx.core.graphics.ColorUtils.calculateLuminance(it) }
            assertEquals(light.sortedDescending(), light)
        }
    }
}
