// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.settings.colorSchemeFor
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ThemePicturesTest {
    private fun colors(vararg parts: Pair<Int, Int>) = ThemePictures.colorsFor(parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()).associate { it.name to it.color!! }

    @Test fun `accent stands out from the picture`() {
        val c = colors(Color.rgb(20, 30, 60) to 900, Color.rgb(255, 140, 40) to 100)
        assertTrue(ColorUtils.calculateContrast(c[KeyboardTheme.COLOR_ACCENT]!!, c[KeyboardTheme.COLOR_BACKGROUND]!!) > 1.9)
        assertEquals(Color.WHITE, c[KeyboardTheme.COLOR_TEXT])
    }

    @Test fun `a picture in one color still gets a visible accent`() {
        val c = colors(Color.rgb(224, 86, 122) to 100)
        assertTrue(ColorUtils.calculateContrast(c[KeyboardTheme.COLOR_ACCENT]!!, c[KeyboardTheme.COLOR_BACKGROUND]!!) > 1.9)
    }

    @Test fun `text of the settings is readable in every plain theme`() {
        val all = listOf(0xFF596D9B, 0xFF7070AE, 0xFFFCE4EC, 0xFF000000, 0xFFE4E6EA, 0xFFB57D58, 0xFF8C705E)
        for (background in all) for (text in listOf(0xFFFFFFFF, 0xFF000000)) for (accent in listOf(0xFFFF7C00, 0xFFFF60FF, background)) {
            val s = colorSchemeFor(androidx.compose.ui.graphics.Color(background), androidx.compose.ui.graphics.Color(text), androidx.compose.ui.graphics.Color(accent))
            assertTrue(ColorUtils.calculateContrast(s.onSurface.toArgb(), s.surface.toArgb()) >= 4.4, "$background $text")
            assertTrue(ColorUtils.calculateContrast(s.primary.toArgb(), s.surfaceContainerHigh.toArgb()) >= 2.8, "$background $accent")
            assertTrue(ColorUtils.calculateContrast(s.onPrimary.toArgb(), s.primary.toArgb()) >= 4.4, "$background $accent")
        }
    }
}
