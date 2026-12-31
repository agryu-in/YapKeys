// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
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
    Segmented(options, selected) { onSelect(it); updateKeyboard() }
}

/** a few options of which one is on, in one quiet bar */
@Composable
internal fun <T> Segmented(options: List<Pair<Int, T>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(modifier.clip(SEGMENTS).background(ink.copy(alpha = 0.07f)).padding(3.dp).selectableGroup()) {
        options.forEach { (name, value) ->
            val on = value == selected
            val back by animateColorAsState(ink.copy(alpha = if (on) 0.92f else 0f), label = "segment")
            Box(
                Modifier.clip(SEGMENT).background(back).selectable(on, role = Role.RadioButton) { onSelect(value) }.heightIn(min = 38.dp).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(name), style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.surface.copy(alpha = 1f) else ink)
            }
        }
    }
}

private val SEGMENTS = RoundedCornerShape(14.dp)
private val SEGMENT = RoundedCornerShape(11.dp)

/** one of several options that need more room than a [Segmented] bar */
@Composable
internal fun Chip(name: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected, onClick, { Text(name) }, Modifier.heightIn(min = 40.dp), shape = RoundedCornerShape(12.dp), border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = scheme.onSurface.copy(alpha = 0.07f), labelColor = scheme.onSurface,
            selectedContainerColor = scheme.onSurface.copy(alpha = 0.92f), selectedLabelColor = scheme.surface.copy(alpha = 1f)
        )
    )
}

@Composable
internal fun LabeledRow(title: Int, content: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(title), Modifier.width(labelWidth).padding(end = 8.dp))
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
        Text(name, Modifier.width(labelWidth).padding(end = 8.dp))
        FineSlider(value, range, name, Modifier.weight(1f), ::updateKeyboard) { if (it.roundToInt() != value.roundToInt()) onChange(it.roundToInt().toFloat()) }
        Text("${value.roundToInt()}", Modifier.width(44.dp), textAlign = TextAlign.End, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
    }
}

/** Material's own slider with a slim line and a round handle */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FineSlider(value: Float, range: IntRange, name: String, modifier: Modifier, onDone: () -> Unit, onChange: (Float) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Slider(
        value, onChange, modifier.semantics { contentDescription = name }, onValueChangeFinished = onDone, valueRange = range.first.toFloat()..range.last.toFloat(),
        thumb = { Box(Modifier.size(20.dp).shadow(2.dp, CircleShape).background(scheme.primary, CircleShape)) },
        track = {
            SliderDefaults.Track(
                it, Modifier.height(4.dp), drawStopIndicator = null, thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
                colors = SliderDefaults.colors(activeTrackColor = scheme.primary, inactiveTrackColor = scheme.onSurface.copy(alpha = 0.16f))
            )
        }
    )
}

/** room for the longest names in one line, where there is room */
private val labelWidth @Composable get() = if (LocalConfiguration.current.screenWidthDp >= 840) 168.dp else 120.dp

