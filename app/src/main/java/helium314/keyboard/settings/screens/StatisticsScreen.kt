// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.TypingDay
import helium314.keyboard.latin.utils.TypingRecord
import helium314.keyboard.latin.utils.TypingStats
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.preferences.PaneSection
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.sqrt

private const val CHART_DAYS = 14
private const val TOP_WORDS = 30
private const val TOP_TYPOS = 8
private const val REFRESH_MS = 2000L

@Composable
fun StatisticsScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    // read, so that the page is updated when a preference changes
    (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val isOn = prefs.getBoolean(Settings.PREF_TYPING_STATS, Defaults.PREF_TYPING_STATS)
    var record by remember { mutableStateOf<TypingRecord?>(null) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    var askKeep by rememberSaveable { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    // the keyboard can be tried on this page, so the numbers follow what is typed
    LaunchedEffect(lifecycleState) {
        do {
            record = withContext(Dispatchers.IO) { TypingStats.read(ctx) }
            delay(REFRESH_MS)
        } while (lifecycleState == Lifecycle.State.RESUMED)
    }
    fun turnOff() = prefs.edit { putBoolean(Settings.PREF_TYPING_STATS, false) }
    fun deleteAll() {
        TypingStats.clear(ctx)
        record = TypingRecord()
    }

    SearchSettingsScreen(onClickBack = onClickBack, title = stringResource(R.string.stats_screen), settings = emptyList()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isOn) PaneSection(stringResource(R.string.stats_about)) { Note(R.string.stats_explanation) }
            SwitchPreference(
                name = stringResource(R.string.stats_switch), key = Settings.PREF_TYPING_STATS, default = Defaults.PREF_TYPING_STATS,
                allowCheckedChange = { on ->
                    askKeep = !on && record != TypingRecord()
                    !askKeep
                }
            )
            val now = record
            if (now != null) {
                val isEmpty = now == TypingRecord()
                if (isOn && isEmpty) PaneSection(stringResource(R.string.stats_empty_title)) { Note(R.string.stats_empty) }
                else if (isOn) Statistics(now)
                // also while off, for what was kept
                if (!isEmpty) Preference(name = stringResource(R.string.stats_delete), onClick = { askDelete = true })
            }
        }
    }
    if (askDelete)
        ConfirmationDialog(
            onDismissRequest = { askDelete = false },
            onConfirmed = { deleteAll() },
            title = { Text(stringResource(R.string.stats_delete)) },
            content = { Text(stringResource(R.string.stats_delete_question)) },
            confirmButtonText = stringResource(R.string.delete)
        )
    if (askKeep)
        ConfirmationDialog(
            onDismissRequest = { askKeep = false },
            // off first, so that nothing is counted after deleting
            onConfirmed = { turnOff(); deleteAll() },
            title = { Text(stringResource(R.string.stats_off_title)) },
            content = { Text(stringResource(R.string.stats_off_question)) },
            confirmButtonText = stringResource(R.string.delete),
            neutralButtonText = stringResource(R.string.stats_keep),
            onNeutral = { askKeep = false; turnOff() }
        )
}

@Composable
private fun Statistics(record: TypingRecord) {
    val today = LocalDate.now()
    val day = record.days[today.toString()] ?: TypingDay()
    PaneSection(stringResource(R.string.stats_today)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Figure(day.words, R.string.stats_words, Modifier.weight(1f))
            Figure(day.letters, R.string.stats_letters, Modifier.weight(1f))
            Figure(day.wordsPerMinute.takeIf { it > 0 }, R.string.stats_speed, Modifier.weight(1f))
        }
    }
    PaneSection(stringResource(R.string.stats_chart)) { WordsPerDay(record.days, today) }
    PaneSection(stringResource(R.string.stats_top_words)) { TopWords(record.words) }
    PaneSection(stringResource(R.string.stats_typos)) { TopTypos(record.typos) }
}

@Composable
private fun Note(text: Int) = Text(stringResource(text), Modifier.padding(top = 4.dp),
    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun formatted(number: Int) = NumberFormat.getIntegerInstance().format(number)

@Composable
private fun Figure(number: Int?, label: Int, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) { }) {
    val unknown = stringResource(R.string.stats_no_speed)
    Text(number?.let { formatted(it) } ?: "–", if (number == null) Modifier.semantics { contentDescription = unknown } else Modifier,
        style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WordsPerDay(days: Map<String, TypingDay>, today: LocalDate) {
    val shown = (CHART_DAYS - 1 downTo 0).map { ago -> today.minusDays(ago.toLong()).let { it to (days[it.toString()]?.words ?: 0) } }
    val (bestDay, most) = shown.maxBy { it.second }
    val date = remember { DateTimeFormatter.ofPattern("d MMM") }
    val description = stringResource(R.string.stats_chart) + ". " + shown.joinToString { (day, words) -> "${day.format(date)}: ${formatted(words)}" }
    val bar = MaterialTheme.colorScheme.primary
    val baseline = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clearAndSetSemantics { contentDescription = description }) {
        shown.forEachIndexed { index, (day, words) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(120.dp).clipToBounds()) {
                    val line = 1.dp.toPx()
                    val floor = size.height - line
                    if (words > 0) {
                        val width = (size.width * 0.64f).coerceAtMost(24.dp.toPx())
                        val height = (floor * words / most).coerceAtLeast(3.dp.toPx())
                        val corner = 4.dp.toPx()
                        // the lower corners are round as well, but below the edge
                        drawRoundRect(bar, Offset((size.width - width) / 2, floor - height), Size(width, height + line + corner), CornerRadius(corner))
                    }
                    drawRect(baseline, Offset(0f, floor), Size(size.width, line))
                }
                // every second day, up to today, as there is little room on a phone
                Text(if (index % 2 == 1) day.dayOfMonth.toString() else "", Modifier.padding(top = 4.dp), maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text(if (most > 0) stringResource(R.string.stats_chart_best, formatted(most), bestDay.format(date)) else stringResource(R.string.stats_chart_empty),
        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun top(counts: Map<String, Int>, number: Int) = counts.entries.sortedByDescending { it.value }.take(number).map { it.key to it.value }

/** the more often a word was used, the larger it is */
@Composable
private fun TopWords(words: Map<String, Int>) {
    val shown = remember(words) { top(words, TOP_WORDS) }
    if (shown.isEmpty()) return Note(R.string.stats_no_words)
    // a word used once or twice is not large, even if no other was used more
    val most = shown.first().second.coerceAtLeast(5)
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
        shown.forEach { (word, count) ->
            val description = word + ", " + pluralStringResource(R.plurals.stats_times, count, count)
            val size = 13 + 17 * sqrt(count.toFloat() / most)
            Text(word, Modifier.align(Alignment.CenterVertically).semantics { contentDescription = description },
                fontSize = size.sp, lineHeight = (size * 1.35f).sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TopTypos(typos: Map<String, Int>) {
    val shown = remember(typos) { top(typos.filterKeys { it.codePointCount(0, it.length) == 2 }, TOP_TYPOS) }
    if (shown.isEmpty()) return Note(R.string.stats_no_typos)
    shown.forEach { (letters, count) ->
        val split = letters.offsetByCodePoints(0, 1)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.stats_typo, letters.substring(0, split), letters.substring(split)), Modifier.weight(1f))
            Text(pluralStringResource(R.plurals.stats_times, count, count), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
