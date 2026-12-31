// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.keyboard.Designs
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.PartColors
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.settings.Settings
import java.io.IOException

/** A picture theme saved with the settings of the Customization page. They are stored like the settings themselves, with the name of the style in front. */
object KeyboardStyles {
    private const val MAX_NAME = 40
    private val keys = setOf(
        Settings.PREF_THEME_STYLE, Settings.PREF_THEME_KEY_BORDERS, Settings.PREF_ICON_STYLE, Settings.PREF_CUSTOM_ICON_NAMES, Settings.PREF_NAVBAR_COLOR,
        Settings.PREF_SHOW_NUMBER_ROW, Settings.PREF_VOICE_KEY_NEXT_TO_SPACE, Settings.PREF_KEY_CORNERS, Settings.PREF_KEY_TRANSPARENCY,
        Settings.PREF_KEY_EFFECT, Settings.PREF_KEY_EFFECT_COLOR, Settings.PREF_KEY_MOTION, Settings.PREF_KEY_GAP, Settings.PREF_LETTER_SIZE, Settings.PREF_FLOATING_CORNERS,
        Settings.PREF_ENABLE_SPLIT_KEYBOARD, Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE,
        Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED, Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE,
        Settings.PREF_SPACE_BAR_TEXT, Settings.PREF_HINT_FONT_SCALE, Settings.PREF_EMOJI_FONT_SCALE, Settings.PREF_EMOJI_KEY_FIT, Settings.PREF_EMOJI_SKIN_TONE,
    )
    private val prefixes = listOf(
        Settings.PREF_KEY_HEIGHT_PREFIX, Settings.PREF_FLOATING_ENABLED_PREFIX, Settings.PREF_FLOATING_WIDTH_PREFIX, Settings.PREF_FLOATING_HEIGHT_PREFIX,
        Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, Settings.PREF_SIDE_PADDING_SCALE_PREFIX, Settings.PREF_SPLIT_SPACER_SCALE_PREFIX,
    )

    private fun isLook(key: String) = key in keys || prefixes.any { key.startsWith(it) }

    /** the prefix alone is a key too, as a style where nothing was changed has no settings */
    private fun prefix(name: String) = "${Settings.PREF_SAVED_STYLE_PREFIX}$name|"

    /** whether a new style can have the [name], which is also part of a file name */
    fun isFree(context: Context, name: String) = name.isNotBlank() && name.length <= MAX_NAME && name.none { it in "/|" || it.isISOControl() }
            && (KeyboardTheme.getAvailableDefaultColors(context.prefs(), false) + KeyboardTheme.THEME_HOLO_WHITE + Designs.all.keys
                + KeyboardTheme.getExistingThemeNames(context.prefs()) + ThemePictures.names(context))
                .none { it.equals(name.replace(' ', '_'), true) || it.equals(name, true) }

    /** Saves the look as it is now with the picture and colors of the theme [from]. False if the picture could not be copied. */
    fun save(context: Context, from: String, name: String): Boolean {
        val prefs = context.prefs()
        if (name != from) {
            try {
                ThemePictures.copy(context, from, name)
            } catch (e: IOException) {
                Log.w("KeyboardStyles", "could not copy picture", e)
                ThemePictures.remove(context, name)
                return false
            }
            KeyboardTheme.storeUserColors(prefs, name, KeyboardTheme.readUserColors(prefs, from))
            PartColors.read(prefs, from).save(prefs, name)
        }
        store(prefs, name)
        return true
    }

    fun store(prefs: SharedPreferences, name: String) {
        val look = prefs.all.filterKeys(::isLook)
        remove(prefs, name)
        prefs.edit {
            putBoolean(prefix(name), true)
            look.forEach { (key, value) -> put(prefix(name) + key, value) }
        }
    }

    /** brings back the settings saved with the style, nothing happens for a picture that was only added */
    fun apply(prefs: SharedPreferences, name: String) {
        if (!prefs.contains(prefix(name))) return
        val all = prefs.all
        prefs.edit {
            all.keys.filter(::isLook).forEach { remove(it) }
            all.forEach { (key, value) -> if (key.startsWith(prefix(name)) && key != prefix(name)) put(key.removePrefix(prefix(name)), value) }
        }
        KeyboardIconsSet.needsReload = true
    }

    fun remove(prefs: SharedPreferences, name: String) =
        prefs.edit { prefs.all.keys.filter { it.startsWith(prefix(name)) }.forEach { remove(it) } }

    private fun SharedPreferences.Editor.put(key: String, value: Any?) {
        when (value) {
            is Boolean -> putBoolean(key, value)
            is Int -> putInt(key, value)
            is Float -> putFloat(key, value)
            is String -> putString(key, value)
        }
    }
}
