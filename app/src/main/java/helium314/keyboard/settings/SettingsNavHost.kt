// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.compose.ui.platform.LocalConfiguration
import helium314.keyboard.settings.design.ThemeColorsScreen
import helium314.keyboard.settings.design.DesignScreen
import helium314.keyboard.latin.R
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavHostController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.settings.getTransitionAnimationScale
import helium314.keyboard.settings.screens.AboutScreen
import helium314.keyboard.settings.screens.AdvancedSettingsScreen
import helium314.keyboard.settings.screens.ColorsScreen
import helium314.keyboard.settings.screens.DebugScreen
import helium314.keyboard.settings.screens.DictionaryScreen
import helium314.keyboard.settings.screens.EmojiClipboardScreen
import helium314.keyboard.settings.screens.GestureTypingScreen
import helium314.keyboard.settings.screens.GesturesScreen
import helium314.keyboard.settings.screens.KeysAndSymbolsScreen
import helium314.keyboard.settings.screens.LanguageScreen
import helium314.keyboard.settings.screens.MainSettingsScreen
import helium314.keyboard.settings.screens.PersonalDictionariesScreen
import helium314.keyboard.settings.screens.PersonalDictionaryScreen
import helium314.keyboard.settings.screens.SecondaryLayoutScreen
import helium314.keyboard.settings.screens.StatisticsScreen
import helium314.keyboard.settings.screens.SubtypeScreen
import helium314.keyboard.settings.screens.TextCorrectionScreen
import helium314.keyboard.settings.screens.ToolbarScreen
import helium314.keyboard.settings.screens.TouchScreen
import helium314.keyboard.settings.screens.TypingScreen
import helium314.keyboard.settings.screens.VoiceScreen
import helium314.keyboard.settings.screens.gesturedata.GestureDataScreen
import helium314.keyboard.settings.screens.gesturedata.ReviewScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsNavHost(
    onClickBack: () -> Unit,
    startDestination: String? = null,
) {
    val navController = rememberNavController()
    val dir = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val target = SettingsDestination.navTarget.collectAsState()

    // duration does not change when system setting changes, but that's rare enough to not care
    val duration = (250 * getTransitionAnimationScale(LocalContext.current)).toInt()
    val animation = tween<IntOffset>(durationMillis = duration)

    fun goBack() {
        if (!navController.popBackStack()) onClickBack()
    }

    Column(Modifier.fillMaxSize()) {
    val tabs = !WindowInsets.isImeVisible // the keyboard needs the room
    val aboveTabs = if (tabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier
    NavHost(
        modifier = Modifier.weight(1f).then(aboveTabs),
        navController = navController,
        startDestination = startDestination ?: SettingsDestination.Settings,
        enterTransition = { slideInHorizontally(initialOffsetX = { +it * dir }, animationSpec = animation) },
        exitTransition = { slideOutHorizontally(targetOffsetX = { -it * dir }, animationSpec = animation) },
        popEnterTransition = { slideInHorizontally(initialOffsetX = { -it * dir }, animationSpec = animation) },
        popExitTransition = { slideOutHorizontally(targetOffsetX = { +it * dir }, animationSpec = animation) }
    ) {
        composable(SettingsDestination.Settings) {
            MainSettingsScreen(onNavigate = { navController.navigate(it) }, onClickBack = ::goBack)
        }
        composable(SettingsDestination.About) {
            AboutScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.TextCorrection) {
            TextCorrectionScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Typing) {
            TypingScreen(onNavigate = { navController.navigate(it) }, onClickBack = ::goBack)
        }
        composable(SettingsDestination.Gestures) {
            GesturesScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Touch) {
            TouchScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.KeysAndSymbols) {
            KeysAndSymbolsScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.EmojiClipboard) {
            EmojiClipboardScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Statistics) {
            StatisticsScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Toolbar) {
            ToolbarScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Look) {
            DesignScreen(section = null, onClickBack = ::goBack)
        }
        composable(SettingsDestination.LookSection + "{section}") {
            DesignScreen(section = it.arguments?.getString("section"), onClickBack = ::goBack)
        }
        composable(SettingsDestination.ThemeColors + "{night}") {
            ThemeColorsScreen(isNight = it.arguments?.getString("night").toBoolean(), onClickBack = ::goBack)
        }
        composable(SettingsDestination.Voice) {
            VoiceScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.GestureTyping) {
            GestureTypingScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.DataGathering) {
            GestureDataScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.DataReview) {
            ReviewScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Advanced) {
            AdvancedSettingsScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Debug) {
            DebugScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.PersonalDictionary + "{locale}") {
            val locale = it.arguments?.getString("locale")?.takeIf { loc -> loc.isNotBlank() }?.constructLocale()
            PersonalDictionaryScreen(
                onClickBack = ::goBack,
                locale = locale
            )
        }
        composable(SettingsDestination.PersonalDictionaries) {
            PersonalDictionariesScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Languages) {
            LanguageScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Dictionaries) {
            DictionaryScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Layouts) {
            SecondaryLayoutScreen(onClickBack = ::goBack)
        }
        composable(SettingsDestination.Colors + "{theme}") {
            ColorsScreen(isNight = false, theme = it.arguments?.getString("theme"), onClickBack = ::goBack)
        }
        composable(SettingsDestination.ColorsNight + "{theme}") {
            ColorsScreen(isNight = true, theme = it.arguments?.getString("theme"), onClickBack = ::goBack)
        }
        composable(SettingsDestination.Subtype + "{subtype}") {
            SubtypeScreen(initialSubtype = it.arguments?.getString("subtype")!!.toSettingsSubtype(), onClickBack = ::goBack)
        }
    }
    if (tabs) SettingsTabs(navController)
    }
    if (target.value != SettingsDestination.Settings/* && target.value != navController.currentBackStackEntry?.destination?.route*/)
        navController.navigate(route = target.value)
}

/** the bar with the most used screens */
@Composable
private fun SettingsTabs(navController: NavHostController) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = route?.let { tabOf(it) }
    val scheme = MaterialTheme.colorScheme
    val narrow = LocalConfiguration.current.screenWidthDp < 480 // only the name of the open tab fits
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).padding(top = 6.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Row(Modifier.pane(RoundedCornerShape(40.dp)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                Triple(SettingsDestination.Settings, R.string.home_title, R.drawable.ic_settings_home),
                Triple(SettingsDestination.Look, R.string.menu_design, R.drawable.ic_settings_appearance),
                Triple(SettingsDestination.Typing, R.string.menu_typing, R.drawable.ic_settings_correction),
                Triple(SettingsDestination.Voice, R.string.voice_tab, R.drawable.sym_keyboard_voice_rounded),
            ).forEach { (destination, name, icon) ->
                val selected = tab == destination
                Row(
                    Modifier.clip(RoundedCornerShape(30.dp)).background(if (selected) scheme.onBackground.copy(alpha = 0.14f) else Color.Transparent)
                        .selectable(selected, role = Role.Tab) {
                            if (route != destination) navController.navigate(destination) {
                                popUpTo(SettingsDestination.Settings) { inclusive = destination == SettingsDestination.Settings }
                                launchSingleTop = true
                            }
                        }.heightIn(min = 48.dp).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val color = scheme.onBackground.copy(alpha = if (selected) 1f else 0.75f)
                    Icon(painterResource(icon), stringResource(name), Modifier.size(24.dp), tint = color)
                    if (selected || !narrow) Text(stringResource(name), color = color, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private val designRoutes = listOf(
    SettingsDestination.Look, SettingsDestination.ThemeColors, SettingsDestination.Colors, SettingsDestination.ColorsNight
)
private val typingRoutes = listOf(
    SettingsDestination.Typing, SettingsDestination.Languages, SettingsDestination.Subtype, SettingsDestination.TextCorrection,
    SettingsDestination.PersonalDictionaries, SettingsDestination.PersonalDictionary, SettingsDestination.Gestures, SettingsDestination.GestureTyping,
    SettingsDestination.Touch, SettingsDestination.KeysAndSymbols, SettingsDestination.Layouts, SettingsDestination.EmojiClipboard
)

/** the tab a page belongs to, routes with an argument start with the name in the lists */
private fun tabOf(route: String) = when {
    route == SettingsDestination.Voice -> SettingsDestination.Voice
    designRoutes.any { route.startsWith(it) } -> SettingsDestination.Look
    typingRoutes.any { route.startsWith(it) } -> SettingsDestination.Typing
    else -> SettingsDestination.Settings
}

object SettingsDestination {
    const val Settings = "settings"
    const val About = "about"
    const val TextCorrection = "text_correction"
    const val Typing = "typing"
    const val Gestures = "gestures"
    const val Touch = "touch"
    const val KeysAndSymbols = "keys_and_symbols"
    const val EmojiClipboard = "emoji_clipboard"
    const val Statistics = "statistics"
    const val Toolbar = "toolbar"
    const val Look = "look"
    const val LookSection = "look/"
    const val ThemeColors = "theme_colors/"
    const val Voice = "voice"
    const val GestureTyping = "gesture_typing"
    const val DataGathering = "data_gathering" // remove when data gathering phase is done (end of 2026 latest)
    const val DataReview = "data_review" // remove when data gathering phase is done (end of 2026 latest)
    const val Advanced = "advanced"
    const val Debug = "debug"
    const val Colors = "colors/"
    const val ColorsNight = "colors_night/"
    const val PersonalDictionaries = "personal_dictionaries"
    const val PersonalDictionary = "personal_dictionary/"
    const val Languages = "languages"
    const val Subtype = "subtype/"
    const val Layouts = "layouts"
    const val Dictionaries = "dictionaries"
    val navTarget = MutableStateFlow(Settings)

    private val navScope = CoroutineScope(Dispatchers.Default)
    fun navigateTo(target: String) {
        if (navTarget.value == target) {
            // triggers recompose twice, but that's ok as it's a rare event
            navTarget.value = Settings
            navScope.launch { delay(10); navTarget.value = target }
        } else
            navTarget.value = target
        navScope.launch { delay(50); navTarget.value = Settings }
    }
}
