// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.R
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class) // the one of the keyboard may load the real settings in the background
class KeyboardHeightTest {
    @Test fun `a closing screen without a size does not make a keyboard without a size`() {
        val res = ApplicationProvider.getApplicationContext<Context>().resources
        res.displayMetrics.heightPixels = 0
        val height = ResourceUtils.getDefaultKeyboardHeight(res, false)
        assertEquals(res.getDimension(R.dimen.config_default_keyboard_height), height.toFloat(), 1f)
    }
}
