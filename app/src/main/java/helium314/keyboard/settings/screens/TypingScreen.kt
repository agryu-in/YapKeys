// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.pane

@Composable
fun TypingScreen(onNavigate: (String) -> Unit, onClickBack: () -> Unit) {
    val sections = typingSections()
    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.menu_typing), settings = emptyList()) {
        SectionGrid(GridCells.Adaptive(260.dp)) {
            items(sections) { SectionPane(it) { onNavigate(it.destination) } }
        }
    }
}

/** a way to another page */
internal class Section(@StringRes val title: Int, @DrawableRes val icon: Int, val destination: String, val description: String? = null)

/** also shown on the home page */
@Composable
internal fun typingSections() = listOfNotNull(
    Section(R.string.language_and_layouts_title, R.drawable.ic_settings_languages, SettingsDestination.Languages,
        SubtypeSettings.getEnabledSubtypes(true).joinToString(", ") { it.displayName() }),
    Section(R.string.menu_correction, R.drawable.ic_settings_correction, SettingsDestination.TextCorrection,
        stringResource(R.string.menu_correction_about)),
    Section(R.string.menu_gestures, R.drawable.ic_settings_gesture, SettingsDestination.Gestures,
        stringResource(R.string.menu_gestures_about)),
    Section(R.string.menu_touch, R.drawable.ic_menu_touch, SettingsDestination.Touch,
        stringResource(R.string.menu_touch_about)),
    Section(R.string.menu_keys_symbols, R.drawable.ic_menu_symbols, SettingsDestination.KeysAndSymbols,
        stringResource(R.string.menu_keys_symbols_about)),
    Section(R.string.menu_emoji_clipboard, R.drawable.sym_keyboard_smiley_rounded, SettingsDestination.EmojiClipboard,
        stringResource(R.string.menu_emoji_clipboard_about)),
    if (JniUtils.sHaveGestureLib) Section(R.string.settings_screen_gesture, R.drawable.ic_settings_gesture, SettingsDestination.GestureTyping,
        stringResource(R.string.menu_gesture_typing_about)) else null,
)

@Composable
internal fun SectionGrid(columns: GridCells, content: LazyGridScope.() -> Unit) = LazyVerticalGrid(
    columns,
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    content = content
)

@Composable
private fun SectionPane(section: Section, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().pane().clickable(onClick = onClick).heightIn(min = 84.dp).padding(horizontal = 18.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically
) {
    Icon(painterResource(section.icon), null, Modifier.size(28.dp))
    Column(Modifier.weight(1f)) {
        Text(stringResource(section.title), style = MaterialTheme.typography.titleMedium)
        if (section.description != null)
            Text(section.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            TypingScreen({}, {})
        }
    }
}
