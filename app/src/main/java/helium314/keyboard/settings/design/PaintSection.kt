// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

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
import androidx.compose.material3.OutlinedButton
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
import helium314.keyboard.settings.dialogs.ColorPickerDialog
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

    /** the chosen colors of what is selected, null for the usual one */
    internal fun selectedColors(): Set<Int?> = group?.let { setOf(colors[part(it)]) }
        ?: codes.map { if (onText) colors.keyText(it) else colors.keyBackground(it) }.toSet()

    internal fun paint(color: Int?) {
        change(group?.let { colors.with(part(it), color) } ?: colors.withKeys(codes, onText, color))
        if (color == null || BASIC_COLORS.any { it.second == color }) return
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

    Column(Modifier.padding(horizontal = 12.dp).fillMaxWidth().pane().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(selectionName(state), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        if (nothing) Note(R.string.paint_tap_note)
        Chips {
            Chip(R.string.paint_whole_group, !state.single) { state.tapMeans(false) }
            Chip(R.string.paint_single_keys, state.single) { state.tapMeans(true) }
        }
        if (!nothing) {
            if (group == null || group.text != null) Chips {
                Chip(group?.backName ?: R.string.paint_what_key, !state.onText) { state.onText = false }
                Chip(group?.textName ?: R.string.paint_what_letter, state.onText) { state.onText = true }
            }
            Swatches(state, hasPicture, paint)
            val isKey = group == null || group.backName == R.string.paint_what_key && group.text != null
            if (isKey && !state.onText && Settings.getValues().mKeyAlpha >= 0) Note(R.string.paint_transparency_note)
            if (group == PaintGroup.POPUP) Note(R.string.paint_popup_note)
        }
        Chips {
            // the picture covers the background
            PaintGroup.entries.filterNot { hasPicture && it == PaintGroup.BACKGROUND }.forEach { Chip(it.title, it == group) { state.choose(it) } }
            KEY_SETS.forEach { (name, keys) -> Chip(name, group == null && state.codes == keys) { state.choose(keys) } }
        }
        Chips {
            OutlinedButton({ paint(null) }, enabled = state.selectedColors().any { it != null }) { Text(stringResource(R.string.paint_usual)) }
            OutlinedButton({ state.undo(); onChanged() }, enabled = state.canUndo) { Text(stringResource(R.string.paint_undo)) }
            OutlinedButton({ state.redo(); onChanged() }, enabled = state.canRedo) { Text(stringResource(R.string.paint_redo)) }
            OutlinedButton({ askReset = true }) { Text(stringResource(R.string.paint_reset)) }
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

@Composable
private fun Swatches(state: PaintState, hasPicture: Boolean, onPick: (Int?) -> Unit) {
    val ctx = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    val selected = state.selectedColors().singleOrNull()
    val ofPicture = remember(state.theme) { if (hasPicture) pictureColors(ThemePictures.palettes(ctx, state.theme)) else emptyList() }
    val recent = state.recent - ofPicture.toSet()
    SwatchRow {
        BASIC_COLORS.forEach { (name, color) -> Swatch(color, stringResource(name), color == selected) { onPick(color) } }
        IconButton({ showPicker = true }, Modifier.size(SWATCH)) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.paint_more_colors)) }
    }
    listOf(R.string.paint_from_picture to ofPicture, R.string.paint_last_used to recent).forEach { (title, colors) ->
        if (colors.isNotEmpty()) {
            Note(title)
            SwatchRow {
                colors.forEach { color -> Swatch(color, stringResource(R.string.paint_color_code, "#%08X".format(color)), color == selected) { onPick(color) } }
            }
        }
    }
    if (showPicker)
        ColorPickerDialog(
            onDismissRequest = { showPicker = false },
            initialColor = selected ?: state.recent.firstOrNull() ?: DEFAULT_COLOR,
            title = selectionName(state),
            showDefault = false,
            onDefault = { },
            onConfirmed = { onPick(it) },
        )
}

private fun pictureColors(palettes: List<List<ColorSetting>>) =
    listOf(KeyboardTheme.COLOR_ACCENT, KeyboardTheme.COLOR_KEYS, KeyboardTheme.COLOR_BACKGROUND)
        .flatMap { name -> palettes.mapNotNull { palette -> palette.firstOrNull { it.name == name }?.color } }
        .map { it or OPAQUE }.distinct().take(MAX_PICTURE_COLORS)

@Composable
internal fun Swatch(color: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier
    Box(Modifier.size(SWATCH).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name }.then(ring).padding(6.dp)) {
        Box(Modifier.fillMaxSize().background(Color(color), CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

@Composable
private fun SwatchRow(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }

@Composable
private fun Chips(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Chip(name: Int, selected: Boolean, onClick: () -> Unit) = Chip(stringResource(name), selected, onClick)

@Composable
private fun Note(text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
internal val BASIC_COLORS = listOf(
    R.string.paint_white to 0xFFFFFF, R.string.paint_light_grey to 0xD0D3D8, R.string.paint_grey to 0x8A8F98, R.string.paint_dark_grey to 0x3A3D44,
    R.string.paint_black to 0x000000, R.string.paint_cream to 0xFFF0D0, R.string.paint_brown to 0x7A4B2A, R.string.paint_red to 0xE5322D,
    R.string.paint_orange to 0xFF8A1F, R.string.paint_yellow to 0xFFD12E, R.string.paint_lime to 0xA8DB3A, R.string.paint_green to 0x2FA84F,
    R.string.paint_teal to 0x14A39A, R.string.paint_sky to 0x5CC4F5, R.string.paint_blue to 0x2A6BF2, R.string.paint_navy to 0x15295C,
    R.string.paint_purple to 0x8A46E0, R.string.paint_pink to 0xFF6FB0,
).map { (name, rgb) -> name to (rgb or OPAQUE) }
private const val DEFAULT_COLOR = OPAQUE or 0x2A6BF2
private const val PREF_RECENT = "paint_recent_colors"
private const val MAX_RECENT = 6
private const val MAX_PICTURE_COLORS = 12
private val SWATCH = 44.dp
