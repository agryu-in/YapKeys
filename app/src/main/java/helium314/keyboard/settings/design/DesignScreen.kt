// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import android.animation.ValueAnimator
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyEffect
import helium314.keyboard.keyboard.KeyMotion
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.keyHeightPref
import helium314.keyboard.latin.settings.setFloatingKeyboardEnabled
import helium314.keyboard.latin.utils.CloseIcon
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.settings.CONTENT_WIDTH
import helium314.keyboard.settings.LocalOpenKeyboard
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.TryKeyboardState
import helium314.keyboard.settings.dialogs.ColorPickerDialog
import helium314.keyboard.settings.pane
import helium314.keyboard.settings.preferences.PreferenceCategory

object DesignSection {
    const val THEMES = "themes"
    const val COLORS = "colors"
    const val KEYS = "keys"
    const val EFFECTS = "effects"
    const val LAYOUT = "layout"
    const val TEXT = "text"

    val names = listOf(
        THEMES to R.string.design_themes, COLORS to R.string.design_colors, KEYS to R.string.design_keys,
        EFFECTS to R.string.design_effects, LAYOUT to R.string.design_layout, TEXT to R.string.design_text,
    )
}

/** Everything about the look, in small sections beside or below a keyboard drawn by the real keyboard's own code. */
@Composable
fun DesignScreen(section: String?, onClickBack: () -> Unit) {
    var open by rememberSaveable(section) { mutableStateOf(DesignSection.names.firstOrNull { it.first == section }?.first ?: DesignSection.THEMES) }
    val paint = rememberPaintState(themeInUse())
    var text by rememberSaveable { mutableStateOf("") }
    ClearForcedTheme()
    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.design_title), settings = emptyList()) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val stageHeight = maxHeight * 0.48f
            val stageWidth = maxWidth * 0.5f
            val stagePaint = paint.takeIf { open == DesignSection.COLORS }
            val wide = maxWidth > TWO_PANES || maxWidth > maxHeight
            val stage = @Composable { Stage(stagePaint, text, wide) { text = it } }
            if (wide)
                Row {
                    Box(Modifier.width(stageWidth).fillMaxHeight(), contentAlignment = Alignment.Center) { stage() }
                    Column(Modifier.weight(1f)) { SectionTabs(open) { open = it }; SectionBody(open, paint) }
                }
            else
                Column {
                    Box(Modifier.fillMaxWidth().heightIn(max = stageHeight)) { stage() }
                    SectionTabs(open) { open = it }
                    SectionBody(open, paint)
                }
        }
    }
}

private val TWO_PANES = 840.dp

/** the theme that is shown now, by day or at night */
@Composable
private fun themeInUse(): String {
    val prefs = currentPrefs()
    val night = SettingsActivity.forceNight
        ?: (ResourceUtils.isNight(LocalContext.current.resources) && prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT))
    return if (night) prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)!!
        else prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)!!
}

@Composable
private fun SectionTabs(open: String, onOpen: (String) -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(open) { list.animateScrollToItem(DesignSection.names.indexOfFirst { it.first == open }) }
    LazyRow(Modifier.fillMaxWidth(), list, PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DesignSection.names) { (section, name) -> Chip(stringResource(name), section == open) { onOpen(section) } }
    }
}

@Composable
private fun SectionBody(section: String, paint: PaintState) = key(section) {
    Column(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(bottom = 16.dp)) {
        when (section) {
            DesignSection.THEMES -> ThemesSection()
            DesignSection.COLORS -> PaintSection(paint) { updateKeyboard() }
            DesignSection.KEYS -> KeysSection()
            DesignSection.EFFECTS -> EffectsSection()
            DesignSection.LAYOUT -> LayoutSection()
            DesignSection.TEXT -> TextSection()
        }
    }
}

/** A text field and the keyboard as it looks now, which types into the field. Without [showHint] an empty field leaves its place to the keyboard. With [paint] its keys are tapped to choose what to color. */
@Composable
private fun Stage(paint: PaintState?, text: String, showHint: Boolean, onText: (String) -> Unit) {
    val changes = (LocalContext.current.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    val now by rememberUpdatedState(text)
    val change by rememberUpdatedState(onText)
    val openKeyboard by rememberUpdatedState(LocalOpenKeyboard.current)
    val state = remember {
        TryKeyboardState(onText = { change(now + it) }, onDelete = { if (now.isNotEmpty()) change(now.dropLast(Character.charCount(now.codePointBefore(now.length)))) }, onOther = { openKeyboard() })
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showHint || paint == null && text.isNotEmpty()) {
            Row(
                Modifier.widthIn(max = CONTENT_WIDTH).fillMaxWidth().pane().heightIn(min = 48.dp).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hint = stringResource(if (paint != null) R.string.design_tap_part else R.string.look_field)
                Text(if (paint != null) hint else text.ifEmpty { hint }, Modifier.weight(1f).padding(vertical = 8.dp), maxLines = 2, overflow = TextOverflow.StartEllipsis,
                    color = if (text.isEmpty() || paint != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                if (text.isNotEmpty() && paint == null) IconButton({ onText("") }) { CloseIcon(R.string.delete) }
            }
            Spacer(Modifier.height(10.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = constraints.maxWidth
            // the views read their look when they are created
            key(changes?.value, LocalConfiguration.current, width, paint) {
                AndroidView(factory = { createKeyboard(it, width, state, paint) })
            }
        }
    }
}

@Composable
private fun KeysSection() {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val sv = Settings.getValues()
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val filled = prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS)
    PreferenceCategory(stringResource(R.string.look_size))
    Group {
        Choice(R.string.look_key_style, listOf(R.string.look_filled to true, R.string.look_letters_only to false), filled) {
            prefs.edit { putBoolean(Settings.PREF_THEME_KEY_BORDERS, it) }
        }
        if (filled) {
            val transparency = prefs.getFloat(Settings.PREF_KEY_TRANSPARENCY, Defaults.PREF_KEY_TRANSPARENCY)
            val ofTheme = 100 - android.graphics.Color.alpha(sv.mColors.get(ColorType.KEY_BACKGROUND)) / 2.55f
            SizeSlider(R.string.look_transparency, if (transparency < 0) ofTheme else transparency, 0..100) { prefs.edit { putFloat(Settings.PREF_KEY_TRANSPARENCY, it) } }
        }
        if (sv.mIsFloatingKeyboard) {
            if (sv.mFloatingHeight > 0) SizeSlider(R.string.look_key_height, floatingKeyHeight(ctx, sv), 24..64) { setFloatingKeyHeight(ctx, it) }
        } else
            PrefSlider(R.string.look_key_height, keyHeightPref(landscape, FoldableUtils.isFolded), Defaults.PREF_KEY_HEIGHT, 32..64)
        SizeSlider(R.string.look_gap, prefs.getFloat(Settings.PREF_KEY_GAP, Defaults.PREF_KEY_GAP), 2..12) {
            keepingFloatingKeyHeight(ctx) { prefs.edit { putFloat(Settings.PREF_KEY_GAP, it) } }
        }
        PrefSlider(R.string.look_corners, Settings.PREF_KEY_CORNERS, Defaults.PREF_KEY_CORNERS, 0..28)
        PrefSlider(R.string.look_letter, Settings.PREF_LETTER_SIZE, Defaults.PREF_LETTER_SIZE, 12..26)
        Text(stringResource(if (sv.mIsFloatingKeyboard) R.string.look_direction_note_floating else R.string.look_direction_note), Modifier.padding(vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SettingRows(Settings.PREF_THEME_STYLE)
    var askReset by remember { mutableStateOf(false) }
    OutlinedButton({ askReset = true }, Modifier.padding(start = 28.dp, top = 8.dp)) { Text(stringResource(R.string.look_reset)) }
    if (askReset)
        ConfirmationDialog(
            onDismissRequest = { askReset = false },
            content = { Text(stringResource(R.string.design_reset_question)) },
            onConfirmed = { keepingFloatingKeyHeight(ctx) { resetLook(prefs) }; updateKeyboard() },
        )
}

@Composable
private fun EffectsSection() {
    val prefs = currentPrefs()
    val sv = Settings.getValues()
    PreferenceCategory(stringResource(R.string.design_effect))
    Group {
        ChipRow(KeyEffect.entries, sv.mKeyEffect, { effectName(it) }) { prefs.edit { putString(Settings.PREF_KEY_EFFECT, it.name) } }
        if (sv.mKeyEffect != KeyEffect.NONE) {
            Text(stringResource(R.string.design_effect_color), Modifier.padding(top = 10.dp, bottom = 4.dp))
            EffectColors(sv.mKeyEffectColor) { prefs.edit { putInt(Settings.PREF_KEY_EFFECT_COLOR, it) }; updateKeyboard() }
        }
    }
    PreferenceCategory(stringResource(R.string.design_motion))
    Group {
        ChipRow(KeyMotion.entries, sv.mKeyMotion, { motionName(it) }) { prefs.edit { putString(Settings.PREF_KEY_MOTION, it.name) } }
        val note = if (ValueAnimator.areAnimatorsEnabled()) R.string.design_try_keys else R.string.design_motion_off
        Text(stringResource(note), Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@StringRes private fun effectName(effect: KeyEffect) = when (effect) {
    KeyEffect.NONE -> R.string.design_effect_none
    KeyEffect.WEB -> R.string.design_effect_web
    KeyEffect.RIPPLE -> R.string.design_effect_ripple
    KeyEffect.GLOW -> R.string.design_effect_glow
    KeyEffect.BORDER -> R.string.design_effect_border
    KeyEffect.SPARKS -> R.string.design_effect_sparks
}

@StringRes private fun motionName(motion: KeyMotion) = when (motion) {
    KeyMotion.NONE -> R.string.design_motion_none
    KeyMotion.SHRINK -> R.string.design_motion_shrink
    KeyMotion.TILT -> R.string.design_motion_tilt
    KeyMotion.BOUNCE -> R.string.design_motion_bounce
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, name: (T) -> Int, onSelect: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { options.forEach { Chip(stringResource(name(it)), it == selected) { onSelect(it); updateKeyboard() } } }

@Composable
internal fun Chip(name: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected, onClick, { Text(name) }, Modifier.heightIn(min = 40.dp), shape = RoundedCornerShape(24.dp),
    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
    border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = MaterialTheme.colorScheme.outline)
)

/** 0 is the accent color of the theme */
@Composable
private fun EffectColors(selected: Int, onSelect: (Int) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val accent = Settings.getValues().mColors.get(ColorType.ACTION_KEY_BACKGROUND)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Swatch(accent, stringResource(R.string.design_accent), selected == 0) { onSelect(0) }
        BASIC_COLORS.forEach { (name, color) -> Swatch(color, stringResource(name), color == selected) { onSelect(color) } }
        if (selected != 0 && BASIC_COLORS.none { it.second == selected })
            Swatch(selected, stringResource(R.string.paint_color_code, "#%06X".format(selected and 0xFFFFFF)), true) { showPicker = true }
        Chip(stringResource(R.string.design_other_color), false) { showPicker = true }
    }
    if (showPicker)
        ColorPickerDialog({ showPicker = false }, if (selected == 0) accent else selected, stringResource(R.string.design_effect_color), false, {}) { onSelect(it) }
}

@Composable
private fun LayoutSection() {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val sv = Settings.getValues()
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    PreferenceCategory(stringResource(R.string.look_keyboard))
    Group {
        Choice(R.string.look_keyboard, listOf(R.string.look_normal to false, R.string.look_floating to true), sv.mIsFloatingKeyboard) { setFloatingKeyboardEnabled(ctx, it) }
        PrefSlider(R.string.look_floating_corners, Settings.PREF_FLOATING_CORNERS, Defaults.PREF_FLOATING_CORNERS, 0..40)
        Choice(R.string.look_layout, listOf(R.string.look_normal to false, R.string.look_split to true), sv.mIsSplitKeyboardEnabled) {
            Settings.getInstance().writeSplitKeyboardEnabled(it, landscape, FoldableUtils.isFolded)
        }
        Choice(R.string.look_number_row, listOf(R.string.look_on to true, R.string.look_off to false), sv.mShowsNumberRow) {
            keepingFloatingKeyHeight(ctx) { prefs.edit { putBoolean(Settings.PREF_SHOW_NUMBER_ROW, it) } }
        }
        Choice(R.string.look_mic, listOf(R.string.look_mic_top to false, R.string.look_mic_space to true), sv.mVoiceKeyNextToSpace) {
            prefs.edit { putBoolean(Settings.PREF_VOICE_KEY_NEXT_TO_SPACE, it) }
        }
    }
    PreferenceCategory(stringResource(R.string.look_category_space))
    SettingRows(
        Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, Settings.PREF_SIDE_PADDING_SCALE_PREFIX,
        Settings.PREF_SPLIT_SPACER_SCALE_PREFIX.takeIf { sv.mIsSplitKeyboardEnabled },
    )
}

@Composable
private fun TextSection() {
    val prefs = currentPrefs()
    PreferenceCategory(stringResource(R.string.look_category_text))
    SettingRows(
        SettingsWithoutKey.CUSTOM_FONT, Settings.PREF_SPACE_BAR_TEXT,
        Settings.PREF_HINT_FONT_SCALE.takeIf { prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS) },
        Settings.PREF_ICON_STYLE, Settings.PREF_CUSTOM_ICON_NAMES,
    )
    PreferenceCategory(stringResource(R.string.look_category_emoji))
    SettingRows(
        SettingsWithoutKey.CUSTOM_EMOJI_FONT, Settings.PREF_EMOJI_FONT_SCALE,
        Settings.PREF_EMOJI_KEY_FIT.takeIf { prefs.getFloat(Settings.PREF_EMOJI_FONT_SCALE, Defaults.PREF_EMOJI_FONT_SCALE) != 1f },
        Settings.PREF_EMOJI_SKIN_TONE.takeIf { prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) >= 24 },
    )
}

/** settings that need a dialog or a file, by their key */
@Composable
internal fun SettingRows(vararg keys: String?) = keys.filterNotNull().forEach { key(it) { SettingsActivity.settingsContainer[it]?.Preference() } }
