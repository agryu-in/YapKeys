// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.compat.AppWorkarounds.TERMUX_X11
import helium314.keyboard.compat.AppWorkarounds.needsRealPaste
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RealPasteTest {
    @Test fun `several lines are pasted as one block in Linux`() = assertTrue(needsRealPaste(TERMUX_X11, "Brown\nChocolate\nCloudy"))
    @Test fun `a single line is typed as before`() = assertFalse(needsRealPaste(TERMUX_X11, "Dark"))
    @Test fun `Android apps are left alone`() = assertFalse(needsRealPaste("org.telegram.messenger", "a\nb"))
}
