// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.app.Application
import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.TypingDay
import helium314.keyboard.latin.utils.TypingRecord
import helium314.keyboard.latin.utils.TypingStats
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ExecutorService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class) // the one of the keyboard may load the real settings in the background
class TypingStatsTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val file get() = File(ctx.noBackupFilesDir, "typing_stats.json")
    private val record get() = TypingStats.read(ctx)
    private val settingsField = Settings::class.java.getDeclaredField("mSettingsValues").apply { isAccessible = true }
    private val settingsBefore = settingsField.get(Settings.getInstance())

    @BeforeTest fun setUp() {
        TypingStats.clear(ctx)
        TypingStats.onDelete(0) // sets the time of the last key, which a former test may have changed
        settings()
    }

    @AfterTest fun tearDown() {
        TypingStats.clear(ctx)
        waitForFile()
        settingsField.set(Settings.getInstance(), settingsBefore)
    }

    private fun settings(on: Boolean = true, incognito: Boolean = false, variation: Int = InputType.TYPE_TEXT_VARIATION_NORMAL) {
        val field = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation }
        val values = Mockito.mock(SettingsValues::class.java)
        fun set(name: String, value: Any) = SettingsValues::class.java.getDeclaredField(name).apply { isAccessible = true }.set(values, value)
        set("mTypingStats", on)
        set("mIncognitoModeEnabled", incognito)
        set("mInputAttributes", InputAttributes(field, false, ctx.packageName))
        settingsField.set(Settings.getInstance(), values)
    }

    /** the file is written and deleted on another thread, one after the other */
    private fun waitForFile() {
        val writer = TypingStats::class.java.getDeclaredField("writer").apply { isAccessible = true }.get(TypingStats) as ExecutorService
        writer.submit(Runnable { }).get()
    }

    private fun forgetMemory() = TypingStats::class.java.getDeclaredField("record").apply { isAccessible = true }.set(TypingStats, null)

    /** types the letters every 200 ms, < is the delete key */
    private fun type(text: String, start: Long = START) = text.forEachIndexed { i, c ->
        val now = start + i * 200
        if (c == '<') TypingStats.onDelete(now) else TypingStats.onLetter(ctx, c.code, now)
    }

    // TypingRecord

    @Test fun `words are counted in total and per day`() {
        val r = TypingRecord().word("2026-01-01", "the").word("2026-01-01", "cat").word("2026-01-02", "the")
        assertEquals(mapOf("the" to 2, "cat" to 1), r.words)
        assertEquals(listOf(2, 1), r.days.values.map { it.words })
    }

    @Test fun `too many words lose the rare ones, not the frequent and the newest`() {
        val full = TypingRecord(words = (2..TypingRecord.MAX_WORDS).associate { "rare$it" to 1 } + ("often" to 9))
        val again = full.word("2026-01-01", "often")
        assertEquals(TypingRecord.MAX_WORDS, again.words.size) // nothing new, nothing lost
        val more = again.word("2026-01-01", "new")
        assertTrue(more.words.size < TypingRecord.MAX_WORDS)
        assertEquals(10, more.words["often"])
        assertEquals(1, more.words["new"])
    }

    @Test fun `the newest 60 days are kept, whatever their order`() {
        val dates = (0L..69L).map { LocalDate.of(2026, 1, 1).plusDays(it).toString() }
        val r = dates.reversed().fold(TypingRecord()) { all, date -> all.day(date) { it.copy(letters = 1) } }
        assertEquals(dates.takeLast(60), r.days.keys.toList())
    }

    @Test fun `speed is five letters a word, and unknown for a short time`() {
        assertEquals(50, TypingDay(letters = 500, millis = 120_000).wordsPerMinute)
        assertEquals(0, TypingDay(letters = 100, millis = 9_999).wordsPerMinute)
        assertEquals(0, TypingDay(letters = 100).wordsPerMinute)
    }

    // TypingStats

    @Test fun `nothing is kept if it is off, in incognito mode or in a password field`() {
        val passwords = listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        val quiet = listOf({ settings(on = false) }, { settings(incognito = true) }) + passwords.map { variation -> { settings(variation = variation) } }
        for (set in quiet) {
            set()
            type("ab<c")
            TypingStats.onWord(ctx, "secret")
            assertEquals(TypingRecord(), record)
        }
    }

    @Test fun `letters and the time between them are counted, but no long pauses`() {
        type("abc")
        type("d", START + 60_000)
        val day = record.days.values.single()
        assertEquals(4, day.letters)
        assertEquals(400L, day.millis)
    }

    @Test fun `another letter after deleting one is a typo`() {
        type("caR<t")
        assertEquals(mapOf("rt" to 1), record.typos)
    }

    @Test fun `the same letter again or a letter after a long pause is no typo`() {
        type("ab<B")
        type("x<", START + 60_000)
        type("y", START + 120_000)
        assertEquals(emptyMap(), record.typos)
    }

    @Test fun `deleting a punctuation mark is no typo of the letter before it`() {
        type("cat.<s")
        assertEquals(emptyMap(), record.typos)
    }

    @Test fun `only real words are kept, in lower case`() {
        for (word in listOf("Hello ", "hello", "Don't", "a1", "x@y", " ", "a".repeat(31))) TypingStats.onWord(ctx, word)
        assertEquals(mapOf("hello" to 2, "don't" to 1), record.words)
    }

    @Test fun `it is still there after a restart, until it is cleared`() {
        TypingStats.onWord(ctx, "hello")
        val before = record
        TypingStats.save(ctx)
        waitForFile()
        forgetMemory()
        assertEquals(before, record)
        TypingStats.clear(ctx)
        waitForFile()
        assertFalse(file.exists())
        assertEquals(TypingRecord(), record)
    }

    @Test fun `a broken file is an empty record`() {
        file.writeText("{")
        forgetMemory()
        assertEquals(TypingRecord(), record)
    }

    private companion object {
        const val START = 1_000_000L
    }
}
