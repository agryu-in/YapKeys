// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** the search in the real keyboard view, without a dictionary, as that needs native code */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class EmojiSearchViewTest {
    private val ime = Robolectric.setupService(LatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()
    private val input = ime.onCreateInputView().also {
        ime.setInputView(it)
        switcher.loadKeyboard(EditorInfo(), Settings.getValues(), 0, null, null)
    }
    private val text get() = input.findViewById<TextView>(R.id.emoji_search_text).text.toString()
    private fun shown(id: Int) = input.findViewById<View>(id).visibility == View.VISIBLE
    private fun type(code: Int) = ime.onCodeInput(code, -1, -1, false)

    @Test fun `the search is above the letters, instead of the strip`() {
        ime.launchEmojiSearch()
        assertTrue(shown(R.id.emoji_search_view) && shown(R.id.keyboard_view))
        assertFalse(shown(R.id.strip_container) || shown(R.id.emoji_palettes_view))
    }

    @Test fun `keys write into the search, also after changing to symbols`() {
        ime.launchEmojiSearch()
        "cat".forEach { type(it.code) }
        type(KeyCode.DELETE)
        type(KeyCode.SYMBOL)
        type('1'.code)
        assertEquals("ca1", text)
        assertTrue(switcher.isSearchingEmoji)
        input.findViewById<View>(R.id.emoji_search_clear).performClick()
        assertEquals("", text)
    }

    @Test fun `the arrow leads back to the emojis`() {
        ime.launchEmojiSearch()
        input.findViewById<View>(R.id.emoji_search_back).performClick()
        assertFalse(switcher.isSearchingEmoji)
        assertTrue(shown(R.id.emoji_palettes_view))
    }

    @Test fun `enter takes the first emoji, and the search stays open`() {
        RecentEmojis.set(listOf("\uD83D\uDE00", "\uD83D\uDC31"))
        ime.launchEmojiSearch()
        type('\n'.code)
        assertTrue(switcher.isSearchingEmoji)
    }

    @Test fun `another key ends the search`() {
        ime.launchEmojiSearch()
        type(KeyCode.UNDO)
        assertFalse(switcher.isSearchingEmoji)
        assertTrue(shown(R.id.strip_container))
    }
}
