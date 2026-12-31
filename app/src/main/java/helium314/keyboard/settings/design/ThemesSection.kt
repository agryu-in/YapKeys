// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawBehind
import helium314.keyboard.keyboard.ColorSetting
import helium314.keyboard.keyboard.Designs
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import helium314.keyboard.settings.pane
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.dialogs.PictureFitDialog
import helium314.keyboard.settings.dialogs.TextInputDialog
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.latin.utils.KeyboardStyles
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.settings.SettingsActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Icon
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.aspectRatio
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.graphics.Color
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.preferences.PreferenceCategory

/** themes made from pictures, ready-made designs, one entry for all the plain colors, and the dark theme */
@Composable
private fun ThemeChoice(title: Int, prefKey: String, isNight: Boolean, default: String) {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val selected = prefs.getString(prefKey, default)!!
    val pictures = ThemePictures.names(ctx)
    val choose = chooseTheme(prefKey, isNight)
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var askRemove by remember { mutableStateOf(false) }
    var askName by remember { mutableStateOf(false) }
    var adjust by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val added = withContext(Dispatchers.IO) { ThemePictures.add(ctx.applicationContext, uri) }
            failed = added == null
            if (added != null) { choose(added); adjust = added }
        }
    }
    PreferenceCategory(stringResource(title))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        pictures.forEach { ThemeTile(it, isNight, it == selected) { KeyboardStyles.apply(prefs, it); choose(it) } }
        Tile(stringResource(R.string.look_add_picture), false, { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Box(it.pane(TILE_SHAPE).aspectRatio(200f / 94f), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_settings_add_picture), null, Modifier.size(32.dp))
            }
        }
    }
    if (failed) Text(stringResource(R.string.look_picture_failed), Modifier.padding(start = 28.dp, top = 6.dp), color = MaterialTheme.colorScheme.error)
    if (selected in pictures) PictureTools(selected, { adjust = selected }, { askName = true }, { askRemove = true })
    PreferenceCategory(stringResource(R.string.design_ready))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Designs.all.keys.forEach { ThemeTile(it, isNight, it == selected) { Designs.apply(prefs, it); choose(it) } }
    }
    Text(stringResource(R.string.design_ready_note), Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PreferenceCategory(stringResource(R.string.design_plain))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Tile(stringResource(R.string.look_all_colors), selected !in pictures && selected !in Designs.all && selected != KeyboardTheme.THEME_DARK,
            { SettingsDestination.navigateTo(SettingsDestination.ThemeColors + isNight) }) { ColorsFan(it) }
        ThemeTile(KeyboardTheme.THEME_DARK, isNight, selected == KeyboardTheme.THEME_DARK) { choose(KeyboardTheme.THEME_DARK) }
    }
    adjust?.let { name ->
        PictureFitDialog(name, { adjust = null }) { ThemePictures.setFit(ctx, name, it); updateKeyboard() }
    }
    if (askName)
        TextInputDialog(
            onDismissRequest = { askName = false },
            onConfirmed = {
                val name = it.trim()
                val saved = KeyboardStyles.save(ctx, selected, name)
                if (saved && name != selected) choose(name)
                Toast.makeText(ctx, if (saved) ctx.getString(R.string.look_style_saved, name) else ctx.getString(R.string.look_style_not_saved), Toast.LENGTH_SHORT).show()
            },
            title = { Text(stringResource(R.string.look_save_style)) },
            description = { Text(stringResource(R.string.look_save_style_note)) },
            confirmButtonText = stringResource(R.string.save),
            initialText = selected,
            textInputLabel = { Text(stringResource(R.string.look_style_name)) },
            checkTextValid = { it.trim() == selected || KeyboardStyles.isFree(ctx, it.trim()) }
        )
    if (askRemove)
        ConfirmationDialog(
            onDismissRequest = { askRemove = false },
            content = { Text(stringResource(R.string.look_remove_picture_question)) },
            confirmButtonText = stringResource(R.string.delete),
            onConfirmed = {
                prefs.edit {
                    if (prefs.getString(Settings.PREF_THEME_COLORS, null) == selected) remove(Settings.PREF_THEME_COLORS)
                    if (prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, null) == selected) remove(Settings.PREF_THEME_COLORS_NIGHT)
                    remove(Settings.PREF_USER_COLORS_PREFIX + selected)
                }
                KeyboardStyles.remove(prefs, selected)
                ThemePictures.remove(ctx, selected)
                onLookFileChanged(ctx)
                updateKeyboard()
            }
        )
}

/** by day, and at night if that is another one */
@Composable
internal fun ThemesSection() {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val dayNight = prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
    ThemeChoice(if (dayNight) R.string.design_pictures_day else R.string.design_pictures, Settings.PREF_THEME_COLORS, false, Defaults.PREF_THEME_COLORS)
    if (dayNight)
        ThemeChoice(R.string.design_pictures_night, Settings.PREF_THEME_COLORS_NIGHT, true, Defaults.PREF_THEME_COLORS_NIGHT)
    PreferenceCategory(stringResource(R.string.design_background))
    Group {
        Choice(R.string.look_day_night, listOf(R.string.look_same_colors to false, R.string.look_different_colors to true), dayNight) {
            (ctx.getActivity() as? SettingsActivity)?.setForceTheme(null, null)
            prefs.edit { putBoolean(Settings.PREF_THEME_DAY_NIGHT, it) }
        }
    }
    SettingRows(SettingsWithoutKey.BACKGROUND_IMAGE, SettingsWithoutKey.BACKGROUND_IMAGE_LANDSCAPE, Settings.PREF_NAVBAR_COLOR)
}

/** what can be done with the picture theme [name]: other colors from the picture, moving it, saving and removing */
@Composable
private fun PictureTools(name: String, onAdjust: () -> Unit, onSave: () -> Unit, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val palettes = remember(name) { ThemePictures.palettes(ctx, name) }
    val current = KeyboardTheme.readUserColors(prefs, name).toSet()
    Text(stringResource(R.string.design_palettes), Modifier.padding(start = 28.dp, top = 10.dp))
    FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        palettes.forEachIndexed { index, palette ->
            PaletteDot(palette, stringResource(R.string.design_palette, index + 1), palette.toSet() == current) {
                KeyboardTheme.writeUserColors(prefs, name, palette)
            }
        }
    }
    FlowRow(Modifier.padding(start = 28.dp, end = 12.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onAdjust) { Text(stringResource(R.string.look_adjust_picture)) }
        OutlinedButton(onSave) { Text(stringResource(R.string.look_save_style)) }
        OutlinedButton(onRemove) { Text(stringResource(R.string.look_remove_picture)) }
    }
}

/** half key, half accent */
@Composable
private fun PaletteDot(palette: List<ColorSetting>, name: String, selected: Boolean, onClick: () -> Unit) {
    fun color(part: String) = androidx.compose.ui.graphics.Color(palette.first { it.name == part }.color!!).copy(alpha = 1f)
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(52.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name }
            .then(if (selected) Modifier.border(3.dp, scheme.primary, CircleShape) else Modifier).padding(6.dp).clip(CircleShape)
            .drawBehind {
                drawRect(color(KeyboardTheme.COLOR_KEYS))
                drawArc(color(KeyboardTheme.COLOR_ACCENT), -45f, 180f, true)
                drawCircle(color(KeyboardTheme.COLOR_TEXT), size.minDimension * 0.12f)
            }.border(1.dp, scheme.outline, CircleShape)
    )
}
