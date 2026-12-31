// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.provider.UserDictionary.Words
import helium314.keyboard.latin.common.decapitalize
import helium314.keyboard.latin.utils.Log
import java.util.Locale

/** Words the user types that no dictionary knows: names, jargon, short forms, stretched words, Telugu in English letters. They go to Android's personal dictionary. */
object LearnedWords {
    private const val TAG = "LearnedWords"
    private const val MAX_LENGTH = 48 // the longest word a dictionary can hold
    private const val FREQUENCY = 250 // what Android's own page for personal words uses

    /** [typed] the way it should be saved, or null if it is not a plain word */
    fun toSave(typed: String, wasAutoCapitalized: Boolean, locale: Locale): String? {
        val word = if (wasAutoCapitalized) typed.decapitalize(locale) else typed
        val plain = word.length in 2..MAX_LENGTH && word.first().isLetterOrDigit() && word.last().let { it != '-' && it != '\'' }
                && word.any { it.isLetter() } && word.count { it.isDigit() } <= 1 // "gr8", but no codes
                && word.all { it.isLetterOrDigit() || Character.getType(it) == Character.NON_SPACING_MARK.toInt()
                        || Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt() || it == '\'' || it == '-' }
        return word.takeIf { plain }
    }

    /** Saves [word] for all languages, as it is known in none. Slow, not for the main thread. */
    @Synchronized
    fun save(context: Context, word: String) {
        // some devices have no personal dictionary, see https://github.com/AnySoftKeyboard/AnySoftKeyboard/issues/490
        runCatching {
            val known = context.contentResolver.query(Words.CONTENT_URI, arrayOf(Words._ID), "${Words.WORD}=?", arrayOf(word), null)
                ?.use { it.count > 0 } ?: return
            if (!known) Words.addWord(context, word, FREQUENCY, null, null as Locale?)
        }.onFailure { Log.w(TAG, "could not save a word", it) }
    }

    /** Words with a shortcut were added by hand and stay. Slow, not for the main thread. */
    @Synchronized
    fun forget(context: Context, word: String) {
        runCatching {
            context.contentResolver.delete(Words.CONTENT_URI, "${Words.WORD}=? AND ${Words.SHORTCUT} IS NULL", arrayOf(word))
        }.onFailure { Log.w(TAG, "could not remove a word", it) }
    }
}
