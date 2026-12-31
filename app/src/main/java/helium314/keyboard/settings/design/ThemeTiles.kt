// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import helium314.keyboard.settings.rememberKeyboardLook
import helium314.keyboard.settings.pane
import helium314.keyboard.settings.KeyboardPicture
import helium314.keyboard.latin.utils.ThemePictures
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ColorThemePickerDialog

/** for pages where a theme of the other time of day can be chosen: it is shown until the page is left */
@Composable
internal fun ClearForcedTheme() {
    val activity = LocalContext.current.getActivity() as? SettingsActivity
    DisposableEffect(Unit) { onDispose { activity?.setForceTheme(null, null) } }
}

/** sets a theme for day or night, and shows it whatever the time of day */
@Composable
internal fun chooseTheme(prefKey: String, isNight: Boolean): (String) -> Unit {
    val ctx = LocalContext.current
    val activity = ctx.getActivity() as? SettingsActivity
    return { theme ->
        val prefs = ctx.prefs()
        if (prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)) activity?.setForceTheme(null, isNight)
        prefs.edit { putString(prefKey, theme) }
        updateKeyboard()
    }
}

internal val TILE_SHAPE = RoundedCornerShape(16.dp)

@Composable
internal fun Tile(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier.width(158.dp), picture: @Composable (Modifier) -> Unit) {
    val ring = if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(21.dp)) else Modifier
    Column(modifier.clip(RoundedCornerShape(21.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        picture(ring.padding(5.dp).clip(TILE_SHAPE).fillMaxWidth())
        Text(name, Modifier.padding(bottom = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
internal fun ThemeTile(theme: String, isNight: Boolean, selected: Boolean, modifier: Modifier = Modifier.width(158.dp), onClick: () -> Unit) {
    val name = theme.getStringResourceOrName("theme_name_", LocalContext.current)
    Tile(name, selected, onClick, modifier) { KeyboardPicture(rememberKeyboardLook(theme, isNight), "", it) }
}

/** a few colorful keyboards on a pile, for all the colors */
@Composable
internal fun ColorsFan(modifier: Modifier) = BoxWithConstraints(modifier.aspectRatio(200f / 94f)) {
    val card = maxWidth * 0.8f
    listOf(
        Triple(KeyboardTheme.THEME_OCEAN, -0.04f, -0.08f), Triple(KeyboardTheme.THEME_WINE, 0.3f, -0.02f),
        Triple(KeyboardTheme.THEME_EMERALD, -0.08f, 0.2f), Triple(KeyboardTheme.THEME_WARM_SAND, 0.34f, 0.25f)
    ).forEach { (theme, x, y) ->
        KeyboardPicture(rememberKeyboardLook(theme), "", Modifier.requiredWidth(card).offset(maxWidth * (x - 0.1f) + (card - maxWidth * 0.8f), maxWidth * y).shadow(4.dp, RoundedCornerShape(9.dp)).clip(RoundedCornerShape(9.dp)))
    }
}

/** all plain color themes, and the way to own colors */
@Composable
fun ThemeColorsScreen(isNight: Boolean, onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = currentPrefs()
    val prefKey = if (isNight) Settings.PREF_THEME_COLORS_NIGHT else Settings.PREF_THEME_COLORS
    val default = if (isNight) Defaults.PREF_THEME_COLORS_NIGHT else Defaults.PREF_THEME_COLORS
    val selected = prefs.getString(prefKey, default)!!
    val pictures = ThemePictures.names(ctx)
    val themes = (KeyboardTheme.getAvailableDefaultColors(prefs, isNight) + KeyboardTheme.getExistingThemeNames(prefs) + selected)
        .distinct().filterNot { it == KeyboardTheme.THEME_DARK || it in pictures }
    val choose = chooseTheme(prefKey, isNight)
    ClearForcedTheme()
    var showOwn by rememberSaveable { mutableStateOf(false) }
    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.look_all_colors), settings = emptyList()) {
        LazyVerticalGrid(
            GridCells.Adaptive(170.dp),
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(themes, { it }) { theme -> ThemeTile(theme, isNight, theme == selected, Modifier) { choose(theme) } }
            item {
                Tile(stringResource(R.string.look_own_colors), false, { showOwn = true }, Modifier) {
                    Box(it.pane(TILE_SHAPE).aspectRatio(200f / 94f), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_plus), null, Modifier.size(32.dp)) }
                }
            }
        }
        if (showOwn)
            ColorThemePickerDialog({ showOwn = false }, SettingsActivity.settingsContainer[prefKey]!!, isNight, default)
    }
}

