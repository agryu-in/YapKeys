// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.provider.Settings.Global
import android.util.DisplayMetrics
import android.view.Display
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min

fun customIconNames(prefs: SharedPreferences) = runCatching {
    Json.decodeFromString<Map<String, String>>(prefs.getString(Settings.PREF_CUSTOM_ICON_NAMES, Defaults.PREF_CUSTOM_ICON_NAMES)!!)
}.getOrElse { emptyMap() }

@SuppressLint("DiscouragedApi")
fun customIconIds(context: Context, prefs: SharedPreferences) = customIconNames(prefs)
    .mapNotNull { entry ->
        val id = runCatching { context.resources.getIdentifier(entry.value, "drawable", context.packageName) }.getOrNull()
        id?.let { entry.key to it }
    }

/** Derive an index from a number of boolean [settingValues], used to access the matching default value in a defaults arraY */
fun findIndexOfDefaultSetting(vararg settingValues: Boolean): Int {
    var i = -1
    return settingValues.sumOf { i++; if (it) 1.shl(i) else 0 }
}

/** Create pref key that is derived from a [number] of boolean conditions. The [index] is as created by [findIndexOfDefaultSetting]. */
fun createPrefKeyForBooleanSettings(prefix: String, index: Int, number: Int): String =
    "${prefix}_${Array(number) { index.shr(it) % 2 == 1 }.joinToString("_")}"

fun getTransitionAnimationScale(context: Context) =
    Global.getFloat(context.contentResolver, Global.TRANSITION_ANIMATION_SCALE, 1f)

fun keyHeightPref(landscape: Boolean, folded: Boolean) =
    createPrefKeyForBooleanSettings(Settings.PREF_KEY_HEIGHT_PREFIX, findIndexOfDefaultSetting(landscape, folded), 2)

/** The shorter side of the screen, which is the same in portrait and landscape, so the floating keyboard is too. Only a foldable has two. */
fun floatingSizeId(metrics: DisplayMetrics) = min(metrics.widthPixels, metrics.heightPixels)

/** The whole screen of the device. The metrics of a context can leave out bars, which are not on the same side in portrait and landscape. */
@Suppress("DEPRECATION") // the replacement needs a context with a window
private fun screenMetrics(context: Context) = DisplayMetrics().also {
    context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(it)
}

fun isFloatingKeyboardEnabled(context: Context) =
    context.prefs().getBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + floatingSizeId(screenMetrics(context)), false)

fun setFloatingKeyboardEnabled(context: Context, enabled: Boolean) =
    context.prefs().edit { putBoolean(Settings.PREF_FLOATING_ENABLED_PREFIX + floatingSizeId(screenMetrics(context)), enabled) }

fun readFloatingHeight(context: Context): Int {
    val metrics = context.resources.displayMetrics
    val screen = screenMetrics(context)
    return context.prefs().getInt(Settings.PREF_FLOATING_HEIGHT_PREFIX + floatingSizeId(screen), max(screen.widthPixels, screen.heightPixels) / 3)
        .let { KeySizes.atMost(it.toFloat(), metrics.heightPixels * MAX_FLOATING_HEIGHT).toInt() } // a size from portrait may be too high for a phone in landscape
}

fun readFloatingWidth(context: Context): Int {
    val metrics = context.resources.displayMetrics
    val id = floatingSizeId(screenMetrics(context))
    return context.prefs().getInt(Settings.PREF_FLOATING_WIDTH_PREFIX + id, id / 2).let { KeySizes.atMost(it.toFloat(), metrics.widthPixels.toFloat()).toInt() }
}

fun setFloatingSize(context: Context, width: Int, height: Int) {
    val id = floatingSizeId(screenMetrics(context))
    context.prefs().edit {
        putInt(Settings.PREF_FLOATING_WIDTH_PREFIX + id, width)
        putInt(Settings.PREF_FLOATING_HEIGHT_PREFIX + id, height)
    }
}

/** part of the screen height for the keys, the rest is for the toolbar and the floating buttons */
const val MAX_FLOATING_HEIGHT = 0.7f

/** an enum stored by its name, [default] if it is not known */
fun <T : Enum<T>> readEnum(prefs: SharedPreferences, key: String, default: T, values: Array<T>): T {
    val name = prefs.getString(key, null)
    return values.firstOrNull { it.name == name } ?: default
}
