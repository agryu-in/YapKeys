// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextAlign
import helium314.keyboard.latin.common.ColorType
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.ColorSetting
import helium314.keyboard.keyboard.Designs
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.Part
import helium314.keyboard.latin.common.PartColors
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.pane

/** Parts that are chosen together: what is behind, and what is written on it. Together they have every [Part]. */
internal enum class PaintGroup(val title: Int, val back: Part, val text: Part? = null, val backName: Int = R.string.paint_what_key, val textName: Int = R.string.paint_what_letter) {
    LETTERS(R.string.paint_letters, Part.LETTER_KEYS, Part.LETTERS),
    NUMBERS(R.string.paint_numbers, Part.NUMBER_KEYS, Part.NUMBERS, textName = R.string.paint_what_number),
    FUNCTION_KEYS(R.string.paint_function_keys, Part.FUNCTION_KEYS, Part.FUNCTION_ICONS, textName = R.string.paint_what_icon),
    SPACE_BAR(R.string.paint_space_bar, Part.SPACE_BAR, Part.SPACE_TEXT, textName = R.string.paint_what_text),
    ENTER_KEY(R.string.paint_enter_key, Part.ENTER_KEY, Part.ENTER_ICON, textName = R.string.paint_what_icon),
    TOP_BAR(R.string.paint_top_bar, Part.TOP_BAR, Part.TOP_ICONS, R.string.paint_what_bar, R.string.paint_what_icons),
    BACKGROUND(R.string.paint_background, Part.BACKGROUND),
    HINTS(R.string.paint_hints, Part.HINTS),
    PRESSED_KEY(R.string.paint_pressed_key, Part.PRESSED_KEY),
    POPUP(R.string.paint_popup, Part.POPUP, Part.POPUP_LETTERS, R.string.paint_background, R.string.paint_letters);

    companion object {
        /** the same order as in PartColors and Key.selectBackgroundDrawable */
        fun of(key: Key) = when {
            PartColors.isNumber(key.code) -> NUMBERS
            key.hasActionKeyBackground() -> ENTER_KEY
            key.hasFunctionalBackground() -> FUNCTION_KEYS
            key.backgroundType == Key.BACKGROUND_TYPE_SPACEBAR -> SPACE_BAR
            else -> LETTERS
        }
    }
}

/** What is selected for painting, either a [group] or the keys with these [codes], and the colors of the [theme] with undo and redo. */
class PaintState internal constructor(private val prefs: SharedPreferences, internal val theme: String) {
    internal var group by mutableStateOf<PaintGroup?>(null)
        private set
    /** lowercase, as in [PartColors] */
    internal var codes by mutableStateOf(emptySet<Int>())
        private set
    /** whether a tap means this key only */
    internal var single by mutableStateOf(false)
        private set
    /** whether the letter gets the color and not the key */
    internal var onText by mutableStateOf(false)
    private var tapped: Key? = null

    private var colors by mutableStateOf(PartColors.read(prefs, theme))
    private var past by mutableStateOf(emptyList<PartColors>())
    private var future by mutableStateOf(emptyList<PartColors>())
    internal var recent by mutableStateOf(prefs.getString(PREF_RECENT, null).orEmpty().split(",").mapNotNull { it.toIntOrNull() })
        private set
    internal val canUndo get() = past.isNotEmpty()
    internal val canRedo get() = future.isNotEmpty()

    /** the colors may have been changed somewhere else, such as by restoring a backup */
    internal fun isCurrent() = colors == PartColors.read(prefs, theme)

    internal fun tap(key: Key) {
        tapped = key
        if (single) {
            val code = Character.toLowerCase(key.code)
            group = null
            codes = if (code in codes) codes - code else codes + code
        } else select(PaintGroup.of(key))
    }

    private fun select(newGroup: PaintGroup?) {
        group = newGroup
        codes = emptySet()
    }

    internal fun choose(newGroup: PaintGroup) {
        tapped = null
        select(newGroup)
    }

    internal fun choose(keys: Set<Int>) {
        tapped = null
        single = true
        group = null
        codes = keys
    }

    /** the key tapped last stays selected, alone or with its group */
    internal fun tapMeans(singleKey: Boolean) {
        if (single == singleKey) return
        single = singleKey
        val key = tapped
        select(if (singleKey || key == null) null else PaintGroup.of(key))
        if (singleKey && key != null) codes = setOf(Character.toLowerCase(key.code))
    }

    private fun part(group: PaintGroup) = if (onText) group.text ?: group.back else group.back

    internal fun colorOf(part: Part): Int? = colors[part]

    /** the chosen colors of what is selected, null for the usual one */
    internal fun selectedColors(): Set<Int?> = group?.let { setOf(colors[part(it)]) }
        ?: codes.map { if (onText) colors.keyText(it) else colors.keyBackground(it) }.toSet()

    internal fun paint(color: Int?) {
        change(group?.let { colors.with(part(it), color) } ?: colors.withKeys(codes, onText, color))
        if (color == null || isShade(color)) return
        recent = (listOf(color) + (recent - color)).take(MAX_RECENT)
        prefs.edit { putString(PREF_RECENT, recent.joinToString(",")) }
    }

    /** back to the theme as it came, a design has colors for its parts */
    internal fun reset() = change(Designs.of(theme)?.parts ?: PartColors())

    private fun change(new: PartColors) {
        past = past + colors
        future = emptyList()
        store(new)
    }

    internal fun undo() {
        val last = past.lastOrNull() ?: return
        past = past.dropLast(1)
        future = future + colors
        store(last)
    }

    internal fun redo() {
        val next = future.lastOrNull() ?: return
        future = future.dropLast(1)
        past = past + colors
        store(next)
    }

    private fun store(new: PartColors) {
        colors = new
        new.save(prefs, theme)
    }
}

@Composable
fun rememberPaintState(theme: String): PaintState {
    val prefs = LocalContext.current.prefs()
    // turning the device makes a new activity, the undo history should outlive it
    return remember(theme) { lastPaintState?.takeIf { it.theme == theme && it.isCurrent() } ?: PaintState(prefs, theme).also { lastPaintState = it } }
}

private var lastPaintState: PaintState? = null

/** the user tapped this key of the preview */
fun PaintState.pick(key: Key) = tap(key)

fun PaintState.pickTopBar() = choose(PaintGroup.TOP_BAR)

fun PaintState.isSelected(key: Key): Boolean = group?.let { it == PaintGroup.of(key) } ?: (Character.toLowerCase(key.code) in codes)

/** chooses what to color, and its color */
@Composable
fun PaintSection(state: PaintState, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val hasPicture = remember(state.theme) { state.theme in ThemePictures.names(ctx) }
    var askReset by remember { mutableStateOf(false) }
    val group = state.group
    val nothing = group == null && state.codes.isEmpty()
    val paint = { color: Int? -> if (state.selectedColors().any { it != color }) { state.paint(color); onChanged() } }

    Column(Modifier.padding(horizontal = 12.dp).fillMaxWidth().pane().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val inside = Modifier.padding(horizontal = 18.dp)
        Row(inside.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Segmented(listOf(R.string.paint_groups to false, R.string.paint_single_keys to true), state.single) { state.tapMeans(it) }
            Spacer(Modifier.weight(1f))
            IconButton({ state.undo(); onChanged() }, enabled = state.canUndo) { Icon(painterResource(R.drawable.ic_undo_rounded), stringResource(R.string.paint_undo)) }
            IconButton({ state.redo(); onChanged() }, enabled = state.canRedo) { Icon(painterResource(R.drawable.ic_redo_rounded), stringResource(R.string.paint_redo)) }
        }
        // a group is marked in the row of parts
        if (group == null) Text(selectionName(state), inside.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        if (state.single) Chips(inside) {
            KEY_SETS.forEach { (name, keys) -> Chip(name, group == null && state.codes == keys) { state.choose(keys) } }
        }
        // the picture covers the background
        else PartRow(PaintGroup.entries.filterNot { hasPicture && it == PaintGroup.BACKGROUND }, state)
        if (nothing) Note(R.string.paint_tap_note, inside)
        else {
            val selected = state.selectedColors().singleOrNull()
            // what is picked for one part must not stay on the sliders for the next
            key(group, state.codes, state.onText && group?.text != null) {
                ColorStudio(selected, inside, {
                    if (group == null || group.text != null) Segmented(
                        listOf((group?.backName ?: R.string.paint_what_key) to false, (group?.textName ?: R.string.paint_what_letter) to true), state.onText
                    ) { state.onText = it }
                }, paint)
            }
            KnownColors(state, hasPicture, inside, paint)
            val isKey = group == null || group.backName == R.string.paint_what_key && group.text != null
            if (isKey && !state.onText && Settings.getValues().mKeyAlpha >= 0) Note(R.string.paint_transparency_note, inside)
            if (group == PaintGroup.POPUP) Note(R.string.paint_popup_note, inside)
        }
        Row(Modifier.padding(horizontal = 8.dp)) {
            val quiet = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
            if (!nothing) TextButton({ paint(null) }, colors = quiet, enabled = state.selectedColors().any { it != null }) { Text(stringResource(R.string.paint_usual)) }
            TextButton({ askReset = true }, colors = quiet) { Text(stringResource(R.string.paint_reset)) }
        }
    }
    if (askReset)
        ConfirmationDialog(
            onDismissRequest = { askReset = false },
            onConfirmed = { state.reset(); onChanged() },
            content = { Text(stringResource(R.string.paint_reset_question)) },
            confirmButtonText = stringResource(R.string.paint_reset),
        )
}

/** colors that are already around: in the picture, and the last ones from the spectrum */
@Composable
private fun KnownColors(state: PaintState, hasPicture: Boolean, modifier: Modifier, onPick: (Int?) -> Unit) {
    val ctx = LocalContext.current
    val selected = state.selectedColors().singleOrNull()
    val ofPicture = remember(state.theme) { if (hasPicture) pictureColors(ThemePictures.palettes(ctx, state.theme)) else emptyList() }
    listOf(R.string.paint_from_picture to ofPicture, R.string.paint_last_used to state.recent - ofPicture.toSet()).forEach { (title, colors) ->
        if (colors.isNotEmpty()) Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Note(title)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                colors.forEach { color -> Swatch(color, stringResource(R.string.paint_color_code, colorCode(color)), color == selected) { onPick(color) } }
            }
        }
    }
}

/** the parts of the keyboard as small keys in the colors they have now */
@Composable
private fun PartRow(groups: List<PaintGroup>, state: PaintState) {
    currentPrefs() // draws again after a change
    val colors = Settings.getValues().mColors
    val scheme = MaterialTheme.colorScheme
    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(groups) { group ->
            val selected = group == state.group
            val sample = group.sample
            Column(
                Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) scheme.onSurface.copy(alpha = 0.12f) else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { state.choose(group) }.padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier.size(48.dp, 40.dp).clip(RoundedCornerShape(10.dp)).background(Color(colors.get(ColorType.MAIN_BACKGROUND)).copy(alpha = 1f))
                        .background(Color(state.colorOf(group.back).takeIf { group != PaintGroup.HINTS } ?: colors.get(sample.back))).border(1.dp, scheme.onSurface.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val text = group.text ?: group.back.takeIf { group == PaintGroup.HINTS }
                    val color = Color(text?.let { state.colorOf(it) } ?: colors.get(sample.text))
                    if (sample.icon != null) Icon(painterResource(sample.icon), null, Modifier.size(22.dp), tint = color)
                    else Text(sample.letter, color = color, style = MaterialTheme.typography.titleMedium)
                }
                Text(stringResource(group.title), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2,
                    color = if (selected) scheme.onSurface else scheme.onSurfaceVariant)
            }
        }
    }
}

private class Sample(val back: ColorType, val text: ColorType, val letter: String = "", val icon: Int? = null)

private val PaintGroup.sample get() = when (this) {
    PaintGroup.LETTERS -> Sample(ColorType.KEY_BACKGROUND, ColorType.KEY_TEXT, "A")
    PaintGroup.NUMBERS -> Sample(ColorType.KEY_BACKGROUND, ColorType.KEY_TEXT, "1")
    PaintGroup.FUNCTION_KEYS -> Sample(ColorType.FUNCTIONAL_KEY_BACKGROUND, ColorType.FUNCTIONAL_KEY_TEXT, icon = R.drawable.sym_keyboard_shift_rounded)
    PaintGroup.SPACE_BAR -> Sample(ColorType.SPACE_BAR_BACKGROUND, ColorType.SPACE_BAR_TEXT, icon = R.drawable.sym_keyboard_space_rounded)
    PaintGroup.ENTER_KEY -> Sample(ColorType.ACTION_KEY_BACKGROUND, ColorType.ACTION_KEY_ICON, icon = R.drawable.sym_keyboard_return_rounded)
    PaintGroup.TOP_BAR -> Sample(ColorType.STRIP_BACKGROUND, ColorType.TOOL_BAR_KEY, icon = R.drawable.sym_keyboard_voice_rounded)
    PaintGroup.BACKGROUND -> Sample(ColorType.MAIN_BACKGROUND, ColorType.KEY_TEXT, "")
    PaintGroup.HINTS -> Sample(ColorType.KEY_BACKGROUND, ColorType.KEY_HINT_TEXT, "%")
    PaintGroup.PRESSED_KEY -> Sample(ColorType.KEY_BACKGROUND, ColorType.KEY_TEXT, "A")
    PaintGroup.POPUP -> Sample(ColorType.POPUP_KEYS_BACKGROUND, ColorType.POPUP_KEY_TEXT, "é")
}

private fun pictureColors(palettes: List<List<ColorSetting>>) =
    listOf(KeyboardTheme.COLOR_ACCENT, KeyboardTheme.COLOR_KEYS, KeyboardTheme.COLOR_BACKGROUND)
        .flatMap { name -> palettes.mapNotNull { palette -> palette.firstOrNull { it.name == name }?.color } }
        .map { it or OPAQUE }.distinct().take(MAX_PICTURE_COLORS)

@Composable
internal fun Swatch(color: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val ring = if (selected) Modifier.border(2.dp, ink, CircleShape) else Modifier
    Box(Modifier.size(SWATCH).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name }.then(ring).padding(6.dp)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).drawBehind { if (color ushr 24 != 0xFF) drawChecks(); drawRect(Color(color)) }.border(1.dp, ink.copy(alpha = 0.16f), CircleShape))
    }
}

@Composable
private fun Chips(modifier: Modifier, content: @Composable () -> Unit) = FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Chip(name: Int, selected: Boolean, onClick: () -> Unit) = Chip(stringResource(name), selected, onClick)

@Composable
private fun Note(text: Int, modifier: Modifier = Modifier) = Text(stringResource(text), modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun selectionName(state: PaintState): String {
    state.group?.let { return stringResource(it.title) }
    val names = state.codes.map { keyName(it) }.distinct()
    return when (names.size) {
        0 -> stringResource(R.string.paint_tap)
        1 -> stringResource(R.string.paint_one_key, names.first())
        else -> stringResource(R.string.paint_some_keys, names.joinToString(", "))
    }
}

@Composable
private fun keyName(code: Int): String = when (code) {
    Constants.CODE_SPACE -> stringResource(R.string.paint_key_space)
    Constants.CODE_ENTER -> stringResource(R.string.paint_key_enter)
    KeyCode.SHIFT -> stringResource(R.string.paint_key_shift)
    KeyCode.DELETE -> stringResource(R.string.paint_key_delete)
    KeyCode.SYMBOL_ALPHA, KeyCode.SYMBOL, KeyCode.ALPHA -> stringResource(R.string.paint_key_symbols)
    else -> if (code > 0) StringUtils.newSingleCodePointString(code).uppercase() else stringResource(R.string.paint_key_other)
}

private val KEY_SETS = listOf(R.string.paint_wasd to "wasd", R.string.paint_vowels to "aeiou").map { (name, keys) -> name to keys.map { it.code }.toSet() }

private const val OPAQUE = 0xFF shl 24
private const val PREF_RECENT = "paint_recent_colors"
private const val MAX_RECENT = 6
private const val MAX_PICTURE_COLORS = 12
private val SWATCH = 44.dp
