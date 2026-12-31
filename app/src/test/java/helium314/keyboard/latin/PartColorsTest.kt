// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.graphics.Color
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.DefaultColors
import helium314.keyboard.latin.common.PaintedColors
import helium314.keyboard.latin.common.Part
import helium314.keyboard.latin.common.PartColors
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PartColorsTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().prefs()
    private val base = DefaultColors(KeyboardTheme.STYLE_MATERIAL, true, 1, 2, 3, 4, 5, 6, 7)

    private fun key(char: Char): Key = Mockito.mock(Key::class.java).also { Mockito.`when`(it.code).thenReturn(char.code) }

    // the preferences outlive a test
    @AfterTest fun cleanUp() = prefs.edit {
        for (theme in listOf(THEME, RENAMED, DESIGN)) {
            remove(Settings.PREF_PART_COLORS_PREFIX + theme)
            remove(Settings.PREF_USER_COLORS_PREFIX + theme)
        }
    }

    @Test fun `colors are the same after saving and reading`() {
        PartColors().with(Part.LETTERS, Color.RED).withKeys(listOf('a'.code, 'b'.code), false, Color.BLUE).withKeys(listOf('a'.code), true, Color.TRANSPARENT).save(prefs, THEME)
        val read = PartColors.read(prefs, THEME)
        assertEquals(Color.RED, read[Part.LETTERS])
        assertNull(read[Part.HINTS])
        assertEquals(listOf(Color.BLUE, Color.BLUE, null), "abc".map { read.keyBackground(it.code) })
        assertEquals(listOf(Color.TRANSPARENT, null), "ab".map { read.keyText(it.code) })
    }

    @Test fun `broken entries are no colors`() {
        for (broken in listOf("", "{", "[1]", "{\"LETTERS\":\"red\"}")) {
            prefs.edit { putString(Settings.PREF_PART_COLORS_PREFIX + THEME, broken) }
            assertTrue(PartColors.read(prefs, THEME).isEmpty, broken)
        }
    }

    @Test fun `a key keeps its color with shift`() {
        val fromUpper = PartColors().withKeys(listOf('A'.code, 'Ä'.code), false, Color.RED)
        assertEquals(List(4) { Color.RED }, "aAäÄ".map { fromUpper.background(key(it)) })
        assertTrue(fromUpper.withKeys(listOf('a'.code, 'ä'.code), false, null).isEmpty)
    }

    @Test fun `numbers have the color of number keys unless one has its own`() {
        val parts = PartColors().with(Part.NUMBER_KEYS, Color.RED).with(Part.NUMBERS, Color.GREEN).withKeys(listOf('5'.code), false, Color.BLUE)
        assertEquals(listOf(Color.RED, Color.BLUE, Color.RED, null), "059a".map { parts.background(key(it)) })
        assertEquals(listOf(Color.GREEN, Color.GREEN, null), "05a".map { parts.text(key(it)) })
    }

    @Test fun `removing a color leaves the others`() {
        val both = PartColors().with(Part.LETTERS, Color.RED).with(Part.HINTS, Color.BLUE)
        val one = both.with(Part.LETTERS, null)
        assertNull(one[Part.LETTERS])
        assertEquals(Color.BLUE, one[Part.HINTS])
        assertEquals(Color.RED, both[Part.LETTERS]) // undo needs the old ones
    }

    @Test fun `a design has its colors until the user removes them all`() {
        assertEquals(0xFFFFE08A.toInt(), PartColors.read(prefs, DESIGN)[Part.NUMBER_KEYS])
        PartColors().save(prefs, DESIGN)
        assertTrue(PartColors.read(prefs, DESIGN).isEmpty)
    }

    @Test fun `every painted part shows up in the theme`() {
        val parts = Part.entries.fold(PartColors()) { colors, part -> colors.with(part, 100 + part.ordinal) }
        val painted = PaintedColors(base, parts)
        val expected = mapOf(
            ColorType.MAIN_BACKGROUND to Part.BACKGROUND, ColorType.NAVIGATION_BAR to Part.BACKGROUND,
            ColorType.STRIP_BACKGROUND to Part.TOP_BAR, ColorType.TOOL_BAR_KEY to Part.TOP_ICONS, ColorType.SUGGESTED_WORD to Part.TOP_ICONS,
            ColorType.KEY_BACKGROUND to Part.LETTER_KEYS, ColorType.KEY_TEXT to Part.LETTERS, ColorType.KEY_HINT_TEXT to Part.HINTS,
            ColorType.FUNCTIONAL_KEY_BACKGROUND to Part.FUNCTION_KEYS, ColorType.FUNCTIONAL_KEY_TEXT to Part.FUNCTION_ICONS, ColorType.KEY_ICON to Part.FUNCTION_ICONS,
            ColorType.SPACE_BAR_BACKGROUND to Part.SPACE_BAR, ColorType.SPACE_BAR_TEXT to Part.SPACE_TEXT,
            ColorType.ACTION_KEY_BACKGROUND to Part.ENTER_KEY, ColorType.ACTION_KEY_ICON to Part.ENTER_ICON,
            ColorType.POPUP_KEYS_BACKGROUND to Part.POPUP, ColorType.KEY_PREVIEW_BACKGROUND to Part.POPUP,
            ColorType.POPUP_KEY_TEXT to Part.POPUP_LETTERS, ColorType.KEY_PREVIEW_TEXT to Part.POPUP_LETTERS,
        )
        for ((type, part) in expected) assertEquals(parts[part], painted.get(type), type.name)
    }

    @Test fun `what is not painted looks like the theme below`() {
        val painted = PaintedColors(base, PartColors().with(Part.LETTERS, Color.RED))
        for (type in ColorType.entries) assertEquals(if (type == ColorType.KEY_TEXT) Color.RED else base.get(type), painted.get(type), type.name)
    }

    @Test fun `renaming a theme keeps what was painted`() {
        KeyboardTheme.storeUserColors(prefs, THEME, emptyList())
        PartColors().with(Part.LETTERS, Color.RED).save(prefs, THEME)
        assertTrue(KeyboardTheme.renameUserColors(THEME, RENAMED, prefs))
        assertEquals(Color.RED, PartColors.read(prefs, RENAMED)[Part.LETTERS])
    }

    private companion object {
        const val THEME = "painted theme"
        const val RENAMED = "painted theme 2"
        const val DESIGN = "design_honey"
    }
}
