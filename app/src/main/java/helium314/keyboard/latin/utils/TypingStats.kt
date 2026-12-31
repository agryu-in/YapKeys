// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
import helium314.keyboard.latin.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

/** what was typed on one day */
@Serializable
data class TypingDay(val letters: Int = 0, val words: Int = 0, val millis: Long = 0) {
    /** five letters count as a word, as usual */
    val wordsPerMinute get() = if (millis < 10_000) 0 else (letters / 5f / (millis / 60_000f)).toInt()
}

/** [typos] are written as the wrong letter followed by the right one */
@Serializable
data class TypingRecord(val days: Map<String, TypingDay> = emptyMap(), val words: Map<String, Int> = emptyMap(), val typos: Map<String, Int> = emptyMap()) {
    fun day(date: String, change: (TypingDay) -> TypingDay) =
        copy(days = (days + (date to change(days[date] ?: TypingDay()))).toSortedMap().let { all -> all.entries.toList().takeLast(MAX_DAYS).associate { it.key to it.value } })

    fun word(date: String, word: String) = day(date) { it.copy(words = it.words + 1) }.copy(words = count(words, word, MAX_WORDS))
    fun typo(wrong: Int, right: Int) = copy(typos = count(typos, String(Character.toChars(wrong)) + String(Character.toChars(right)), MAX_TYPOS))

    companion object {
        private const val MAX_DAYS = 60
        const val MAX_WORDS = 1500
        private const val MAX_TYPOS = 300

        /** one more of [name]. When there are too many, the rarest half goes. */
        fun count(all: Map<String, Int>, name: String, max: Int): Map<String, Int> {
            val counted = all + (name to (all[name] ?: 0) + 1)
            return if (counted.size <= max) counted else counted.entries.sortedByDescending { it.value }.take(max / 2).associate { it.key to it.value } + (name to counted.getValue(name))
        }
    }
}

/** Typing statistics. Only kept if the user turned them on, only on this device, and never for passwords or incognito fields. */
object TypingStats {
    private const val FILE = "typing_stats.json"
    private const val PAUSE_MS = 3000L
    private var record: TypingRecord? = null
    private var changed = false
    private var lastKey = 0L
    /** the letter typed last, and the one that was deleted right after typing it */
    private var lastLetter = 0
    private var deleted = 0
    private val writer = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(context.noBackupFilesDir, FILE)
    private fun isOn() = Settings.getValues().run {
        mTypingStats && !mIncognitoModeEnabled && !mInputAttributes.mIsPasswordField && !InputTypeUtils.isUriOrEmailType(mInputAttributes.mInputType)
    }

    /** many scripts write vowels as marks on a letter */
    private fun isWordCharacter(c: Char) = c.isLetter() || c.category == CharCategory.NON_SPACING_MARK || c.category == CharCategory.COMBINING_SPACING_MARK || c in "'’"

    @Synchronized fun read(context: Context): TypingRecord = record ?: try {
        file(context).takeIf { it.isFile }?.let { Json.decodeFromString<TypingRecord>(it.readText()) }
    } catch (e: Exception) {
        Log.w("TypingStats", "cannot read", e)
        null
    }.let { it ?: TypingRecord() }.also { record = it }

    fun onLetter(context: Context, letter: Int, now: Long) {
        if (!isOn()) return
        if (!Character.isLetterOrDigit(letter)) { // deleting it says nothing about the letter before
            lastLetter = 0
            deleted = 0
            return
        }
        val pause = now - lastKey
        val small = Character.toLowerCase(letter)
        change(context) { old ->
            val typed = old.day(today()) { it.copy(letters = it.letters + 1, millis = it.millis + if (pause in 1..PAUSE_MS) pause else 0) }
            if (deleted != 0 && deleted != small && pause < PAUSE_MS) typed.typo(deleted, small) else typed
        }
        deleted = 0
        lastLetter = small
        lastKey = now
    }

    fun onDelete(now: Long) {
        // only the first delete says which letter was wrong
        deleted = if (now - lastKey < PAUSE_MS) lastLetter else 0
        lastLetter = 0
        lastKey = now
    }

    fun onWord(context: Context, word: String) {
        val clean = word.trim().lowercase()
        if (!isOn() || clean.length !in 1..30 || clean.none { it.isLetter() } || clean.any { !isWordCharacter(it) }) return
        change(context) { it.word(today(), clean) }
    }

    @Synchronized private fun change(context: Context, how: (TypingRecord) -> TypingRecord) {
        record = how(read(context))
        changed = true
    }

    /** when the keyboard closes */
    @Synchronized fun save(context: Context) {
        val now = record ?: return
        if (!changed) return
        changed = false
        writer.execute {
            try {
                val temp = File(context.noBackupFilesDir, "$FILE.new")
                temp.writeText(Json.encodeToString(now))
                if (!temp.renameTo(file(context))) Log.w("TypingStats", "not saved")
            } catch (e: Exception) {
                Log.w("TypingStats", "not saved", e)
            }
        }
    }

    @Synchronized fun clear(context: Context) {
        record = TypingRecord()
        changed = false
        lastLetter = 0
        deleted = 0
        writer.execute { file(context).delete() }
    }

    fun today(): String = LocalDate.now().toString()
}
