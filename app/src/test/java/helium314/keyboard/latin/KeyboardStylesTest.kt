// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.KeyboardStyles
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class KeyboardStylesTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = ctx.prefs()
    private val gap get() = prefs.getFloat(Settings.PREF_KEY_GAP, -1f)

    @Test fun `a style brings back its own settings and leaves others alone`() {
        prefs.edit { clear() } // other tests share them
        prefs.edit { putFloat(Settings.PREF_KEY_GAP, 3f); putInt("floating_width2400", 900); putBoolean(Settings.PREF_AUTO_CAP, true) }
        KeyboardStyles.store(prefs, "A")
        prefs.edit { putFloat(Settings.PREF_KEY_GAP, 9f); putInt("floating_width2400", 500); putFloat(Settings.PREF_KEY_CORNERS, 1f); putBoolean(Settings.PREF_AUTO_CAP, false) }
        KeyboardStyles.store(prefs, "A2")
        KeyboardStyles.apply(prefs, "A")
        assertEquals(3f, gap)
        assertEquals(900, prefs.getInt("floating_width2400", 0))
        assertFalse(prefs.contains(Settings.PREF_KEY_CORNERS)) // it was at its default
        assertFalse(prefs.getBoolean(Settings.PREF_AUTO_CAP, true))
        KeyboardStyles.remove(prefs, "A")
        KeyboardStyles.apply(prefs, "A2")
        assertEquals(9f, gap)
    }

    @Test fun `a picture that was only added changes no settings`() {
        prefs.edit { putFloat(Settings.PREF_KEY_GAP, 4f) }
        KeyboardStyles.apply(prefs, "Picture 1")
        assertEquals(4f, gap)
    }

    @Test fun `saving copies picture and colors, and names are used once`() {
        File(DeviceProtectedUtils.getFilesDir(ctx), ThemePictures.FILE_PREFIX + "Picture 1").writeText("picture")
        KeyboardTheme.storeUserColors(prefs, "Picture 1", ThemePictures.colorsFor(intArrayOf(-1)))
        assertTrue(KeyboardStyles.save(ctx, "Picture 1", "Spider"))
        assertTrue("Spider" in ThemePictures.names(ctx) && "Picture 1" in ThemePictures.names(ctx))
        assertEquals(KeyboardTheme.readUserColors(prefs, "Picture 1"), KeyboardTheme.readUserColors(prefs, "Spider"))
        for (name in listOf("spider", "Dark", "Black mint", "", "a/b", "a|b")) assertFalse(KeyboardStyles.isFree(ctx, name), name)
        assertTrue(KeyboardStyles.isFree(ctx, "Spider 2"))
        assertFalse(KeyboardStyles.save(ctx, "not there", "New"))
    }
}
