// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import helium314.keyboard.settings.pane
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ColumnScope
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.settings.KeySizes
import helium314.keyboard.latin.settings.MAX_FLOATING_HEIGHT
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.settings.keyHeightPref
import helium314.keyboard.latin.settings.setFloatingSize
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import kotlin.math.roundToInt

/** Fonts and pictures are files. A changed preference is what makes the settings load again and the preview draw again. */
fun onLookFileChanged(ctx: Context) {
    val prefs = ctx.prefs()
    prefs.edit { putInt("look_files", prefs.getInt("look_files", 0) + 1) }
}

/** the preferences, and the calling composable is updated when any of them changes */
@Composable
internal fun currentPrefs(): SharedPreferences {
    (LocalContext.current.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    return LocalContext.current.prefs()
}

@Composable
internal fun Group(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.padding(horizontal = 12.dp).fillMaxWidth().pane().padding(horizontal = 18.dp, vertical = 10.dp), content = content)

/** resets the controls above the button. Position, width and mode of the floating keyboard are left as they are. */
internal fun resetLook(prefs: SharedPreferences) = prefs.edit {
    listOf(
        Settings.PREF_THEME_STYLE, Settings.PREF_THEME_COLORS, Settings.PREF_THEME_COLORS_NIGHT, Settings.PREF_THEME_DAY_NIGHT,
        Settings.PREF_THEME_KEY_BORDERS,
        Settings.PREF_SHOW_NUMBER_ROW, Settings.PREF_VOICE_KEY_NEXT_TO_SPACE, Settings.PREF_KEY_CORNERS, Settings.PREF_KEY_GAP, Settings.PREF_KEY_TRANSPARENCY, Settings.PREF_KEY_EFFECT, Settings.PREF_KEY_EFFECT_COLOR, Settings.PREF_KEY_MOTION,
        Settings.PREF_LETTER_SIZE, Settings.PREF_FLOATING_CORNERS, Settings.PREF_ENABLE_SPLIT_KEYBOARD,
        Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE, Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED,
        Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE
    ).forEach { remove(it) }
    for (landscape in listOf(false, true)) for (folded in listOf(false, true)) remove(keyHeightPref(landscape, folded))
}

/** the floating keyboard is resized by hand, so the height of its keys follows from its size */
internal fun floatingKeyHeight(ctx: Context, sv: SettingsValues): Float {
    val res = ctx.resources
    return KeySizes.keyHeight(sv.mFloatingHeight.toFloat(), sv.mKeyGap, KeySizes.rows(sv.mShowsNumberRow), KeySizes.paddings(res, 0f)) /
            res.displayMetrics.density
}

internal fun setFloatingKeyHeight(ctx: Context, height: Float) {
    val res = ctx.resources
    val sv = Settings.getValues()
    if (sv.mFloatingHeight <= 0) return // only the toolbar is shown while a hardware keyboard is connected
    val pixels = KeySizes.keyboardHeight(height * res.displayMetrics.density, sv.mKeyGap, KeySizes.rows(sv.mShowsNumberRow), KeySizes.paddings(res, 0f))
    // the rest is for the toolbar and the floating buttons, which must stay on the screen
    val max = res.displayMetrics.heightPixels * MAX_FLOATING_HEIGHT
    setFloatingSize(ctx, sv.mFloatingWidth, pixels.coerceAtMost(max).roundToInt())
}

/** makes the floating keyboard higher or lower when rows or gaps change, instead of squeezing the keys */
internal fun keepingFloatingKeyHeight(ctx: Context, change: () -> Unit) {
    val before = Settings.getValues()
    val height = floatingKeyHeight(ctx, before)
    change()
    if (before.mIsFloatingKeyboard) setFloatingKeyHeight(ctx, height)
}

internal fun updateKeyboard() = KeyboardSwitcher.getInstance().setThemeNeedsReload()

@Composable
internal fun <T> Choice(title: Int, options: List<Pair<Int, T>>, selected: T, onSelect: (T) -> Unit) = LabeledRow(title) {
    options.forEach { (name, value) ->
        FilterChip(selected = value == selected, onClick = { onSelect(value); updateKeyboard() }, label = { Text(stringResource(name)) },
            shape = RoundedCornerShape(24.dp), modifier = Modifier.heightIn(min = 40.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary
            ), border = FilterChipDefaults.filterChipBorder(true, value == selected, borderColor = MaterialTheme.colorScheme.outline))
    }
}

@Composable
internal fun LabeledRow(title: Int, content: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(title), Modifier.width(LABEL_WIDTH).padding(end = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
internal fun PrefSlider(title: Int, key: String, default: Float, range: IntRange) {
    val prefs = currentPrefs()
    SizeSlider(title, prefs.getFloat(key, default), range) { prefs.edit { putFloat(key, it) } }
}

@Composable
internal fun SizeSlider(title: Int, value: Float, range: IntRange, onChange: (Float) -> Unit) {
    val name = stringResource(title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.width(LABEL_WIDTH).padding(end = 8.dp))
        Slider(
            value = value,
            onValueChange = { if (it.roundToInt() != value.roundToInt()) onChange(it.roundToInt().toFloat()) },
            onValueChangeFinished = ::updateKeyboard,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = name }
        )
        Text("${value.roundToInt()}", Modifier.widthIn(min = 40.dp).padding(start = 12.dp))
    }
}

internal val LABEL_WIDTH = 120.dp

