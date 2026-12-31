// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import helium314.keyboard.settings.rememberKeyboardLook
import helium314.keyboard.settings.pane
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.design.DesignSection
import helium314.keyboard.settings.KeyboardPicture
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.Defaults
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.settings.initPreview
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.screens.gesturedata.END_DATE_EPOCH_MILLIS
import helium314.keyboard.settings.screens.gesturedata.TWO_WEEKS_IN_MILLIS

@Composable
fun MainSettingsScreen(onNavigate: (String) -> Unit, onClickBack: () -> Unit) {
    val groups = listOf(
        R.string.menu_make_it_yours to listOf(
            Section(R.string.menu_themes, R.drawable.ic_menu_themes, SettingsDestination.LookSection + DesignSection.THEMES),
            Section(R.string.menu_colors, R.drawable.ic_settings_appearance, SettingsDestination.LookSection + DesignSection.COLORS),
            Section(R.string.menu_keys, R.drawable.ic_settings_keyboard, SettingsDestination.LookSection + DesignSection.KEYS),
            Section(R.string.menu_effects, R.drawable.ic_menu_effects, SettingsDestination.LookSection + DesignSection.EFFECTS),
            Section(R.string.menu_layout, R.drawable.ic_floating_resize, SettingsDestination.LookSection + DesignSection.LAYOUT),
            Section(R.string.menu_text_icons, R.drawable.ic_menu_text, SettingsDestination.LookSection + DesignSection.TEXT),
        ),
        R.string.menu_typing to typingSections(),
        R.string.menu_more to listOfNotNull(
            Section(R.string.voice_settings, R.drawable.sym_keyboard_voice_rounded, SettingsDestination.Voice),
            Section(R.string.settings_screen_toolbar, R.drawable.ic_settings_toolbar, SettingsDestination.Toolbar),
            Section(R.string.dictionary_settings_category, R.drawable.ic_dictionary, SettingsDestination.Dictionaries),
            Section(R.string.menu_statistics, R.drawable.ic_menu_statistics, SettingsDestination.Statistics),
            Section(R.string.menu_backup_advanced, R.drawable.ic_settings_advanced, SettingsDestination.Advanced),
            Section(R.string.settings_screen_about, R.drawable.ic_settings_about, SettingsDestination.About),
            // we don't even show the menu if data gathering phase ended more than 2 weeks ago
            if (JniUtils.sHaveGestureLib && System.currentTimeMillis() < END_DATE_EPOCH_MILLIS + TWO_WEEKS_IN_MILLIS)
                Section(R.string.gesture_data_screen, R.drawable.ic_settings_gesture, SettingsDestination.DataGathering) else null,
        ),
    )
    val width = LocalConfiguration.current.screenWidthDp
    val columns = if (width < 600) 2 else if (width < 1000) 3 else 6 // the groups have 6 panes, so the rows are full
    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.english_ime_name),
        settings = emptyList(),
    ) {
        SectionGrid(GridCells.Fixed(columns)) {
            item(span = { GridItemSpan(maxLineSpan) }) { ThemeHero { onNavigate(SettingsDestination.Look) } }
            groups.forEach { (title, sections) ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(title), Modifier.padding(start = 12.dp, top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                }
                items(sections) { SectionTile(it) { onNavigate(it.destination) } }
            }
        }
    }
}

/** the icon above the name, as two of them must fit next to each other on a phone */
@Composable
private fun SectionTile(section: Section, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().pane().clickable(onClick = onClick).heightIn(min = 108.dp).padding(14.dp),
    verticalArrangement = Arrangement.SpaceBetween
) {
    Icon(painterResource(section.icon), null, Modifier.size(26.dp))
    Text(stringResource(section.title), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
}

/** the theme the keyboard wears now */
@Composable
private fun ThemeHero(onClick: () -> Unit) {
    val ctx = LocalContext.current
    (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value // to follow changes
    val prefs = ctx.prefs()
    val night = ResourceUtils.isNight(ctx.resources) && prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
    val theme = if (night) prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)!!
        else prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)!!
    val name = theme.getStringResourceOrName("theme_name_", ctx)
    BoxWithConstraints(Modifier.fillMaxWidth().pane(RoundedCornerShape(32.dp)).clickable(onClick = onClick).padding(16.dp)) {
        val picture: @Composable (Modifier) -> Unit = {
            KeyboardPicture(rememberKeyboardLook(theme, night), name, it.shadow(14.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)))
        }
        val text: @Composable () -> Unit = {
            Text(name, style = MaterialTheme.typography.displayMedium)
            Text(stringResource(R.string.home_your_theme), style = MaterialTheme.typography.bodyLarge)
        }
        if (maxWidth > 700.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.widthIn(max = 640.dp).weight(1f))
                Column(Modifier.weight(0.8f)) { text() }
            }
        else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { picture(Modifier.fillMaxWidth()); text() }
    }
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen({}, {})
        }
    }
}
