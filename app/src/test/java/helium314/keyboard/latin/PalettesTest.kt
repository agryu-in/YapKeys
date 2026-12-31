// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.utils.ThemePictures
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PalettesTest {
    private fun picture(vararg parts: Pair<Int, Int>) = parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()
    private fun grey(value: Int) = Color.rgb(value, value, value)

    /** black to white, single colors, and mixes that are the same in every run */
    private val pictures = Random(1).let { random ->
        (0..255 step 5).map { picture(grey(it) to 10) } +
            listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.CYAN, Color.MAGENTA, Color.rgb(224, 86, 122)).map { picture(it to 10) } +
            List(300) { picture(*Array(random.nextInt(2, 6)) { (random.nextInt() or Color.BLACK) to random.nextInt(1, 20) }) }
    }

    private fun palettes(pixels: IntArray) = ThemePictures.palettesFor(pixels).map { palette -> palette.associate { it.name to it.color!! } }

    /** [check] gets each palette of each picture */
    private fun forAll(check: (colors: Map<String, Int>, about: String) -> Unit) = pictures.forEach { pixels ->
        palettes(pixels).forEachIndexed { i, colors -> check(colors, "palette $i of ${pixels.distinct().map { Integer.toHexString(it) }}: $colors") }
    }

    @Test fun `text is readable on the keys over the picture`() = forAll { c, about ->
        val texts = mapOf(
            KeyboardTheme.COLOR_KEYS to listOf(KeyboardTheme.COLOR_TEXT, KeyboardTheme.COLOR_HINT_TEXT),
            KeyboardTheme.COLOR_FUNCTIONAL_KEYS to listOf(KeyboardTheme.COLOR_TEXT),
            KeyboardTheme.COLOR_SPACEBAR to listOf(KeyboardTheme.COLOR_SPACEBAR_TEXT),
        )
        for ((key, names) in texts) for (name in names) {
            val seen = ColorUtils.compositeColors(c.getValue(key), c.getValue(KeyboardTheme.COLOR_BACKGROUND))
            assertTrue(ColorUtils.calculateContrast(c.getValue(name), seen) >= 3, "$name on $key, $about")
        }
    }

    @Test fun `suggestions are readable over the picture`() = forAll { c, about ->
        assertTrue(ColorUtils.calculateContrast(c.getValue(KeyboardTheme.COLOR_SUGGESTION_TEXT), c.getValue(KeyboardTheme.COLOR_BACKGROUND)) >= 3, about)
    }

    @Test fun `accents stand out from the picture`() = forAll { c, about ->
        assertTrue(ColorUtils.calculateContrast(c.getValue(KeyboardTheme.COLOR_ACCENT), c.getValue(KeyboardTheme.COLOR_BACKGROUND)) > 1.9, about)
    }

    @Test fun `a new theme gets the first palette`() {
        for (pixels in pictures) assertEquals(ThemePictures.palettesFor(pixels).first(), ThemePictures.colorsFor(pixels))
    }

    @Test fun `each strong color of the picture is offered as accent`() {
        val accents = palettes(picture(Color.BLACK to 900, Color.RED to 60, Color.YELLOW to 40)).map { it.getValue(KeyboardTheme.COLOR_ACCENT) }
        assertTrue(Color.RED in accents && Color.YELLOW in accents, "$accents")
    }
}
