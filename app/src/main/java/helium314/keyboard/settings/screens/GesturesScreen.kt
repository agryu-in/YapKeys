// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.FingerSwipes
import helium314.keyboard.keyboard.KeyboardActionListener.SwipeAction
import helium314.keyboard.keyboard.SwipeCommand
import helium314.keyboard.keyboard.SwipeDirection
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.CONTENT_WIDTH
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ListPickerDialog
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.PreferenceCategory
import helium314.keyboard.settings.preferences.SwitchPreference

@Composable
fun GesturesScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    // read, so that the page is updated when a preference changes
    (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val spaceSwipes = listOf(Settings.readHorizontalSpaceSwipe(prefs), Settings.readVerticalSpaceSwipe(prefs))
    val hasTouchpad = SwipeAction.TOUCHPAD_MODE in spaceSwipes
    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.gesture_screen), settings = emptyList()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(bottom = 16.dp)
        ) {
            PreferenceCategory(stringResource(R.string.gesture_two_fingers))
            SwitchPreference(
                name = stringResource(R.string.gesture_two_fingers_switch), key = Settings.PREF_TWO_FINGER_SWIPES,
                default = Defaults.PREF_TWO_FINGER_SWIPES, description = stringResource(R.string.gesture_switch_summary)
            )
            if (prefs.getBoolean(Settings.PREF_TWO_FINGER_SWIPES, Defaults.PREF_TWO_FINGER_SWIPES)) SwipeRows(2)

            PreferenceCategory(stringResource(R.string.gesture_three_fingers))
            SwitchPreference(
                name = stringResource(R.string.gesture_three_fingers_switch), key = Settings.PREF_THREE_FINGER_SWIPES,
                default = Defaults.PREF_THREE_FINGER_SWIPES, description = stringResource(R.string.gesture_switch_summary)
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.gesture_three_fingers_note),
                    Modifier.widthIn(max = CONTENT_WIDTH).fillMaxWidth().padding(horizontal = 28.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (prefs.getBoolean(Settings.PREF_THREE_FINGER_SWIPES, Defaults.PREF_THREE_FINGER_SWIPES)) SwipeRows(3)

            PreferenceCategory(stringResource(R.string.gesture_space_delete))
            listOfNotNull(
                Settings.PREF_SPACE_HORIZONTAL_SWIPE,
                Settings.PREF_SPACE_VERTICAL_SWIPE,
                Settings.PREF_LANGUAGE_SWIPE_DISTANCE.takeIf { SwipeAction.SWITCH_LANGUAGE in spaceSwipes },
                Settings.PREF_TOUCHPAD_SENSITIVITY.takeIf { hasTouchpad },
                Settings.PREF_TOUCHPAD_EDGE_SCROLL.takeIf { hasTouchpad },
                Settings.PREF_DELETE_SWIPE,
                Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE.takeIf { Settings.readToolbarMode(prefs) != ToolbarMode.HIDDEN },
            ).forEach { key(it) { SettingsActivity.settingsContainer[it]?.Preference() } }
        }
    }
}

@Composable
private fun SwipeRows(fingers: Int) = SwipeDirection.entries.forEach { SwipeRow(fingers, it) }

@Composable
private fun SwipeRow(fingers: Int, direction: SwipeDirection) {
    val prefs = LocalContext.current.prefs()
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val command = FingerSwipes.command(prefs, fingers, direction)
    val prefKey = FingerSwipes.prefKey(fingers, direction)
    val name = stringResource(when (direction) {
        SwipeDirection.UP -> R.string.up
        SwipeDirection.DOWN -> R.string.down
        SwipeDirection.LEFT -> R.string.left
        SwipeDirection.RIGHT -> R.string.right
    })
    val swipe = stringResource(R.string.gesture_swipe, stringResource(if (fingers == 2) R.string.gesture_two_fingers else R.string.gesture_three_fingers), name)
    Preference(name = name, description = stringResource(command.title), onClick = { showDialog = true }) {
        SwipePicture(fingers, direction, swipe)
    }
    if (showDialog)
        ListPickerDialog(
            onDismissRequest = { showDialog = false },
            items = SwipeCommand.entries,
            onItemSelected = { prefs.edit { putString(prefKey, it.name) } },
            selectedItem = command,
            title = { Text(swipe) },
            getItemName = { stringResource(it.title) },
            onDefault = { prefs.edit { remove(prefKey) } }
        )
}

/** the fingers as dots, and an arrow where they go */
@Composable
private fun SwipePicture(fingers: Int, direction: SwipeDirection, description: String) {
    val dots = MaterialTheme.colorScheme.primary
    val arrow = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(38.dp).semantics { contentDescription = description }) {
        val turn = when (direction) {
            SwipeDirection.UP -> 0f
            SwipeDirection.RIGHT -> 90f
            SwipeDirection.DOWN -> 180f
            SwipeDirection.LEFT -> 270f
        }
        rotate(turn) {
            val unit = size.width / 10
            val tip = Offset(center.x, unit)
            fun line(from: Offset) = drawLine(arrow, from, tip, unit * 0.7f, StrokeCap.Round)
            line(Offset(center.x, unit * 6))
            line(Offset(center.x - unit * 2, unit * 3))
            line(Offset(center.x + unit * 2, unit * 3))
            repeat(fingers) { drawCircle(dots, unit * 1.1f, Offset(center.x + (it - (fingers - 1) / 2f) * unit * 2.9f, unit * 8.5f)) }
        }
    }
}
