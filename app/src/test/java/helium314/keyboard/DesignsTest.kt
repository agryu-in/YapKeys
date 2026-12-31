// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import android.graphics.Color
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.PaintedColors
import helium314.keyboard.latin.common.DefaultColors
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.keyboard.Design
import helium314.keyboard.keyboard.Designs
import helium314.keyboard.latin.common.Part
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.isBrightColor
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DesignsTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = ctx.prefs()

    /** names all designs that are hard to read, not only the first one */
    private fun assertContrast(atLeast: Double, colors: (Design) -> Pair<Int, Int>) {
        val bad = Designs.all.mapValues { (_, design) -> colors(design).let { (text, key) -> ColorUtils.calculateContrast(text, key) } }.filterValues { it < atLeast }
        assertEquals(emptyMap(), bad)
    }

    private val Design.numberKeys get() = parts[Part.NUMBER_KEYS] ?: keys

    @Test fun `every design has a name to show`() {
        for (name in Designs.all.keys)
            assertNotEquals(0, ctx.resources.getIdentifier("theme_name_$name", "string", ctx.packageName), name)
    }

    @Test fun `letters are readable`() = assertContrast(4.0) { it.text to it.keys }
    @Test fun `text of the space bar is readable`() = assertContrast(4.0) { it.text to (it.parts[Part.SPACE_BAR] ?: it.keys) }
    @Test fun `numbers are readable`() = assertContrast(2.5) { (it.parts[Part.NUMBERS] ?: it.text) to it.numberKeys }
    @Test fun `hints are readable on letters`() = assertContrast(2.5) { (it.parts[Part.HINTS] ?: it.text) to it.keys }
    @Test fun `hints are readable on numbers`() = assertContrast(2.5) { (it.parts[Part.HINTS] ?: it.text) to it.numberKeys }
    @Test fun `function icons are readable`() = assertContrast(2.5) { (it.parts[Part.FUNCTION_ICONS] ?: it.text) to it.functional }

    /** without a color of its own it is white, or dark grey on a bright key, see DefaultColors */
    @Test fun `the enter icon is readable`() =
        assertContrast(2.5) { (it.parts[Part.ENTER_ICON] ?: if (isBrightColor(it.accent)) Color.DKGRAY else Color.WHITE) to it.accent }

    /** the icon has the accent color while shift is on, which is not one of the parts */
    @Test fun `the shift icon does not vanish while shift is on`() = assertContrast(2.0) {
        val base = DefaultColors(KeyboardTheme.STYLE_MATERIAL, true, it.accent, it.background, it.keys, it.functional, it.keys, it.text, it.text)
        PaintedColors(base, it.parts).get(ColorType.SHIFT_KEY_ICON) to it.functional
    }

    @Test fun `applying a design stores how its keys look and move`() {
        for ((name, design) in Designs.all) {
            prefs.edit { putFloat(Settings.PREF_KEY_TRANSPARENCY, 50f); putBoolean(Settings.PREF_THEME_KEY_BORDERS, false) }
            Designs.apply(prefs, name)
            assertEquals(design.effect.name, prefs.getString(Settings.PREF_KEY_EFFECT, null), name)
            assertEquals(design.effectColor, prefs.getInt(Settings.PREF_KEY_EFFECT_COLOR, 0), name)
            assertEquals(design.motion.name, prefs.getString(Settings.PREF_KEY_MOTION, null), name)
            assertEquals(design.corners, prefs.getFloat(Settings.PREF_KEY_CORNERS, -1f), name)
            assertTrue(prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, false), name)
            assertFalse(prefs.contains(Settings.PREF_KEY_TRANSPARENCY), name)
        }
    }

    @Test fun `a theme that is not a design changes no settings`() {
        prefs.edit { putFloat(Settings.PREF_KEY_CORNERS, 7f) }
        Designs.apply(prefs, "dark")
        assertEquals(7f, prefs.getFloat(Settings.PREF_KEY_CORNERS, -1f))
    }
}
