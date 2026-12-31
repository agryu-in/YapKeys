// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.Designs
import helium314.keyboard.latin.common.Part
import helium314.keyboard.latin.common.PartColors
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
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class StyleLookTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = ctx.prefs()

    @Test fun `a saved style keeps painted parts, effect and motion`() {
        File(DeviceProtectedUtils.getFilesDir(ctx), ThemePictures.FILE_PREFIX + "Look 1").writeText("picture")
        PartColors().with(Part.LETTERS, Color.RED).withKeys(listOf('a'.code), false, Color.BLUE).save(prefs, "Look 1")
        Designs.apply(prefs, "design_neon")
        assertTrue(KeyboardStyles.save(ctx, "Look 1", "Look 2"))

        PartColors().save(prefs, "Look 1")
        Designs.apply(prefs, "design_paper")
        KeyboardStyles.apply(prefs, "Look 2")

        val neon = Designs.of("design_neon")!!
        assertEquals(neon.effect.name, prefs.getString(Settings.PREF_KEY_EFFECT, null))
        assertEquals(neon.effectColor, prefs.getInt(Settings.PREF_KEY_EFFECT_COLOR, 0))
        assertEquals(neon.motion.name, prefs.getString(Settings.PREF_KEY_MOTION, null))
        assertEquals(neon.corners, prefs.getFloat(Settings.PREF_KEY_CORNERS, -1f))
        val parts = PartColors.read(prefs, "Look 2")
        assertEquals(Color.RED, parts[Part.LETTERS])
        assertEquals(Color.BLUE, parts.keyBackground('a'.code))
    }

    @Test fun `removing a style also removes its painted parts`() {
        PartColors().with(Part.LETTERS, Color.RED).save(prefs, "Look 3")
        ThemePictures.remove(ctx, "Look 3")
        assertTrue(PartColors.read(prefs, "Look 3").isEmpty)
    }
}
