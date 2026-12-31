// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.common

import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.TypedArray
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import helium314.keyboard.keyboard.Designs
import helium314.keyboard.keyboard.Key
import helium314.keyboard.latin.common.ColorType.*
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import kotlinx.serialization.json.Json

/** what can have a color of its own. The names are stored. */
enum class Part {
    BACKGROUND, TOP_BAR, TOP_ICONS, LETTER_KEYS, LETTERS, HINTS, NUMBER_KEYS, NUMBERS, FUNCTION_KEYS, FUNCTION_ICONS,
    SPACE_BAR, SPACE_TEXT, ENTER_KEY, ENTER_ICON, PRESSED_KEY, POPUP, POPUP_LETTERS
}

/**
 * The colors the user gave to single parts or keys of a theme, on top of the colors of the theme.
 * A key is known by the lowercase code of its letter, so that it keeps its color with shift.
 */
data class PartColors(private val colors: Map<String, Int> = emptyMap()) {
    val isEmpty get() = colors.isEmpty()

    operator fun get(part: Part) = colors[part.name]
    fun keyBackground(code: Int) = colors[keyName(code, BACK)]
    fun keyText(code: Int) = colors[keyName(code, TEXT)]

    fun with(part: Part, color: Int?) = with(listOf(part.name), color)
    fun withKeys(codes: Collection<Int>, text: Boolean, color: Int?) = with(codes.map { keyName(it, if (text) TEXT else BACK) }, color)
    private fun with(names: List<String>, color: Int?) = PartColors(if (color == null) colors - names.toSet() else colors + names.associateWith { color })

    /** the color of this key if it is not the usual one of its kind, null otherwise */
    fun background(key: Key): Int? = keyBackground(key.code) ?: if (isNumber(key.code)) get(Part.NUMBER_KEYS) else null
    fun text(key: Key): Int? = keyText(key.code) ?: if (isNumber(key.code)) get(Part.NUMBERS) else null

    fun save(prefs: SharedPreferences, theme: String) = prefs.edit {
        // an empty entry, as a design has colors for its parts by default
        putString(Settings.PREF_PART_COLORS_PREFIX + theme, Json.encodeToString(colors))
    }

    companion object {
        private const val BACK = "back"
        private const val TEXT = "text"
        private fun keyName(code: Int, what: String) = "key ${Character.toLowerCase(code)} $what"
        fun isNumber(code: Int) = code in '0'.code..'9'.code

        fun read(prefs: SharedPreferences, theme: String): PartColors {
            val text = prefs.getString(Settings.PREF_PART_COLORS_PREFIX + theme, null) ?: return Designs.of(theme)?.parts ?: PartColors()
            return try {
                PartColors(Json.decodeFromString(text))
            } catch (e: IllegalArgumentException) {
                Log.w("PartColors", "cannot read the colors of $theme", e)
                Designs.of(theme)?.parts ?: PartColors()
            }
        }
    }
}

/** a theme with [parts] painted over */
class PaintedColors(private val base: Colors, val parts: PartColors) : Colors by base {
    /** The accent shows that shift is on. If it cannot be seen on a painted key, one that can and that differs from the icon without shift. */
    private val shiftIcon: Int? by lazy {
        if (parts[Part.FUNCTION_KEYS] == null && parts[Part.FUNCTION_ICONS] == null) return@lazy null
        val key = ColorUtils.setAlphaComponent(get(FUNCTIONAL_KEY_BACKGROUND), 255)
        val usual = get(KEY_ICON)
        listOf(base.get(SHIFT_KEY_ICON), Color.BLACK, Color.WHITE)
            .firstOrNull { it != usual && ColorUtils.calculateContrast(it or 0xFF000000.toInt(), key) >= 2.5 }
    }

    private fun painted(type: ColorType): Int? = when (type) {
        KEY_BACKGROUND -> parts[Part.LETTER_KEYS]
        FUNCTIONAL_KEY_BACKGROUND -> parts[Part.FUNCTION_KEYS]
        SPACE_BAR_BACKGROUND -> parts[Part.SPACE_BAR]
        ACTION_KEY_BACKGROUND -> parts[Part.ENTER_KEY]
        KEY_TEXT -> parts[Part.LETTERS]
        FUNCTIONAL_KEY_TEXT, KEY_ICON -> parts[Part.FUNCTION_ICONS]
        KEY_HINT_TEXT -> parts[Part.HINTS]
        SPACE_BAR_TEXT -> parts[Part.SPACE_TEXT]
        ACTION_KEY_ICON -> parts[Part.ENTER_ICON]
        MAIN_BACKGROUND, NAVIGATION_BAR -> parts[Part.BACKGROUND]
        STRIP_BACKGROUND -> parts[Part.TOP_BAR]
        TOOL_BAR_KEY, TOOL_BAR_EXPAND_KEY, SUGGESTED_WORD, SUGGESTION_TYPED_WORD, SUGGESTION_VALID_WORD, SUGGESTION_AUTO_CORRECT -> parts[Part.TOP_ICONS]
        SHIFT_KEY_ICON -> shiftIcon
        KEY_PREVIEW_BACKGROUND, POPUP_KEYS_BACKGROUND -> parts[Part.POPUP]
        KEY_PREVIEW_TEXT, POPUP_KEY_TEXT, POPUP_KEY_ICON -> parts[Part.POPUP_LETTERS]
        else -> null
    }

    override fun get(color: ColorType) = painted(color) ?: base.get(color)

    // would use the colors of the base otherwise
    override fun selectAndColorDrawable(attr: TypedArray, color: ColorType) = super<Colors>.selectAndColorDrawable(attr, color)

    override fun setColor(drawable: Drawable, color: ColorType) {
        val isKey = color in KEY_TYPES
        val paint = painted(color)
        when {
            isKey && (paint != null || parts[Part.PRESSED_KEY] != null) -> {
                val empty = paint == null && !hasKeyBorders && (color == KEY_BACKGROUND || color == FUNCTIONAL_KEY_BACKGROUND)
                tint(drawable, keyStates(if (empty) Color.TRANSPARENT else get(color), get(KEY_TEXT), parts[Part.PRESSED_KEY], paint != null))
            }
            paint == null || isKey -> base.setColor(drawable, color)
            color == STRIP_BACKGROUND || color == POPUP_KEYS_BACKGROUND -> tint(drawable, pressed(ColorUtils.blendARGB(paint, get(KEY_TEXT), 0.25f), paint))
            else -> { DrawableCompat.setTintList(drawable, null); drawable.colorFilter = colorFilter(paint) }
        }
    }

    override fun setColor(view: ImageView, color: ColorType) {
        val paint = painted(color) ?: return base.setColor(view, color)
        view.drawable?.let { DrawableCompat.setTintList(it, null) }
        view.colorFilter = colorFilter(paint)
    }

    override fun setBackground(view: View, color: ColorType) {
        val paint = painted(color)
        if (paint == null || color == MAIN_BACKGROUND && base.hasPicture) return base.setBackground(view, color)
        if (view.background == null) view.setBackgroundColor(Color.WHITE)
        if (color == STRIP_BACKGROUND) setColor(view.background, color)
        else view.background.colorFilter = colorFilter(paint)
    }

    private fun tint(drawable: Drawable, colors: ColorStateList) {
        DrawableCompat.setTintMode(drawable, PorterDuff.Mode.MULTIPLY)
        DrawableCompat.setTintList(drawable, colors)
    }

    companion object {
        private val KEY_TYPES = setOf(KEY_BACKGROUND, FUNCTIONAL_KEY_BACKGROUND, SPACE_BAR_BACKGROUND, ACTION_KEY_BACKGROUND)
        private fun pressed(pressed: Int, normal: Int) =
            ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(pressed, normal))

        /** A key in this color, always visible while it is pressed. The transparency of the keys is not for a color the user chose for this part. */
        fun keyStates(color: Int, textColor: Int, pressed: Int?, chosen: Boolean): ColorStateList {
            val alpha = if (chosen) -1 else Settings.getValues()?.mKeyAlpha ?: -1
            val usual = seeThroughKey(color, textColor, if (alpha < 0) Color.alpha(color) else alpha)
            return pressed(pressed ?: usual.getColorForState(intArrayOf(android.R.attr.state_pressed), color), usual.getColorForState(intArrayOf(), color))
        }
    }
}
