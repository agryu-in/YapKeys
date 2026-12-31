// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LearnedWordsTest {
    private fun save(word: String, autoCapitalized: Boolean = false) = LearnedWords.toSave(word, autoCapitalized, Locale.UK)

    @Test fun `Telugu in English letters is a word`() {
        listOf("cheppu", "ela", "unnav", "bagunnava", "don't", "చెప్పు").forEach { assertEquals(it, save(it)) }
    }

    @Test fun `short forms, jargon and stretched words are words`() {
        listOf("btw", "pls", "gr8", "b4", "2moro", "heyyy", "broooooo", "PLS").forEach { assertEquals(it, save(it)) }
    }

    @Test fun `the first word of a message loses its automatic capital, a name keeps its own`() {
        assertEquals("nenu", save("Nenu", autoCapitalized = true))
        assertEquals("Ravi", save("Ravi"))
    }

    @Test fun `codes, addresses and single letters are not saved`() {
        listOf("", "k", "AB12CD", "482913", "a@b.com", "example.com", "two words", "x_y", "-ab", "ab-", "a".repeat(49)).forEach { assertNull(save(it), it) }
    }
}
