// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EmojiSearchTextTest {
    @Test fun `letters are added at the end`() = assertEquals("cat", "cat".fold("") { text, char -> editSearchText(text, char.code)!! })

    @Test fun `delete removes one character, also a combined one`() {
        assertEquals("ca", editSearchText("cat", KeyCode.DELETE))
        assertEquals("a", editSearchText("ae\u0301", KeyCode.DELETE))
        assertEquals("", editSearchText("", KeyCode.DELETE))
    }

    @Test fun `only one space between words`() {
        assertEquals("", editSearchText("", ' '.code))
        assertEquals("red ", editSearchText("red", ' '.code))
        assertEquals("red ", editSearchText("red ", ' '.code))
    }

    @Test fun `keys that are no text do not change it`() {
        assertNull(editSearchText("cat", KeyCode.CLIPBOARD))
        assertNull(editSearchText("cat", '\n'.code))
    }
}
