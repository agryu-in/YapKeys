// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.common.Part
import helium314.keyboard.latin.common.PartColors
import helium314.keyboard.latin.settings.Settings

/** A ready-made design: a theme with colors for some parts, and what the keys do when they are pressed. */
class Design(
    val accent: Int, val background: Int, val keys: Int, val functional: Int, val text: Int,
    val effect: KeyEffect, val effectColor: Int, val motion: KeyMotion, val corners: Float, parts: Map<Part, Int> = emptyMap(),
) {
    val parts = parts.entries.fold(PartColors()) { colors, (part, color) -> colors.with(part, color) }
}

object Designs {
    private fun c(rgb: Long) = (0xFF000000 or rgb).toInt()

    /** the names are stored, what is shown is the string theme_name_<name> */
    val all: Map<String, Design> = mapOf(
        "design_honey" to Design(c(0xD7263D), c(0xFFF3C4), c(0xFFC933), c(0xD7263D), c(0x3A2500), KeyEffect.BORDER, c(0xFFFFFF), KeyMotion.BOUNCE, 14f,
            mapOf(Part.FUNCTION_ICONS to c(0xFFFFFF), Part.NUMBER_KEYS to c(0xFFE08A), Part.PRESSED_KEY to c(0xFFB000), Part.ENTER_ICON to c(0xFFFFFF))),
        "design_night_cat" to Design(c(0xFF6FB5), c(0x15131A), c(0x2C2733), c(0x3B2A3A), c(0xFFD9EC), KeyEffect.SPARKS, c(0xFF6FB5), KeyMotion.TILT, 16f,
            mapOf(Part.FUNCTION_ICONS to c(0xFF6FB5), Part.NUMBERS to c(0xFF6FB5), Part.HINTS to c(0xB98AA3))),
        "design_web" to Design(c(0xE62429), c(0x0B0F1E), c(0x1B2440), c(0x7A1216), c(0xF4F6FF), KeyEffect.WEB, c(0xFFFFFF), KeyMotion.SHRINK, 10f,
            mapOf(Part.NUMBER_KEYS to c(0x7A1216), Part.FUNCTION_ICONS to c(0xFFFFFF), Part.POPUP to c(0xE62429), Part.POPUP_LETTERS to c(0xFFFFFF), Part.ENTER_ICON to c(0xFFFFFF))),
        "design_neon" to Design(c(0x00F0FF), c(0x07060D), c(0x141225), c(0x1D1240), c(0xE9E6FF), KeyEffect.GLOW, c(0xFF2BD6), KeyMotion.SHRINK, 8f,
            mapOf(Part.NUMBERS to c(0x00F0FF), Part.FUNCTION_ICONS to c(0xFF2BD6), Part.HINTS to c(0x7D78B8), Part.SPACE_BAR to c(0x1D1240), Part.ENTER_ICON to c(0x07060D))),
        "design_strawberry" to Design(c(0xE8476B), c(0xFFE3E8), c(0xFFFFFF), c(0xFFC2CE), c(0x5A1F2E), KeyEffect.RIPPLE, c(0xFF8FA6), KeyMotion.BOUNCE, 18f,
            mapOf(Part.FUNCTION_ICONS to c(0xC2314F), Part.NUMBER_KEYS to c(0xFFF1F4), Part.ENTER_ICON to c(0xFFFFFF))),
        "design_arcade" to Design(c(0x1F8F38), c(0x2A62F5), c(0xF2B36B), c(0x1F8F38), c(0x20160A), KeyEffect.BORDER, c(0xFFE600), KeyMotion.SHRINK, 4f,
            mapOf(Part.NUMBER_KEYS to c(0xE9F0FF), Part.FUNCTION_ICONS to c(0xFFFFFF), Part.TOP_ICONS to c(0xFFFFFF), Part.ENTER_ICON to c(0xFFFFFF))),
        "design_deep_sea" to Design(c(0x4FD8C7), c(0x06212B), c(0x0D3A49), c(0x0A2C38), c(0xDDF7F4), KeyEffect.RIPPLE, c(0x4FD8C7), KeyMotion.NONE, 20f,
            mapOf(Part.NUMBERS to c(0x4FD8C7), Part.HINTS to c(0x6BA3A8), Part.FUNCTION_ICONS to c(0x9FE8DE), Part.ENTER_ICON to c(0x06212B))),
        "design_paper" to Design(c(0x3A3A3A), c(0xF3EEE3), c(0xFFFDF8), c(0xE2D9C6), c(0x2B2B2B), KeyEffect.SPARKS, c(0x8A6F4D), KeyMotion.TILT, 6f,
            mapOf(Part.HINTS to c(0x9C8F78), Part.ENTER_ICON to c(0xFFFFFF))),
    )

    fun of(theme: String) = all[theme]

    /** a design also brings its corners, effect and motion, sizes stay as they are */
    fun apply(prefs: SharedPreferences, theme: String) {
        val design = of(theme) ?: return
        prefs.edit {
            putString(Settings.PREF_KEY_EFFECT, design.effect.name)
            putInt(Settings.PREF_KEY_EFFECT_COLOR, design.effectColor)
            putString(Settings.PREF_KEY_MOTION, design.motion.name)
            putFloat(Settings.PREF_KEY_CORNERS, design.corners)
            putBoolean(Settings.PREF_THEME_KEY_BORDERS, true)
            remove(Settings.PREF_KEY_TRANSPARENCY)
        }
    }
}
