// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.util.DisplayMetrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class FloatingSizeTest {
    private fun id(width: Int, height: Int) = floatingSizeId(DisplayMetrics().apply { widthPixels = width; heightPixels = height })

    @Test fun `portrait and landscape share one size`() = assertEquals(id(2400, 3392), id(3392, 2400))
    @Test fun `a folded screen has its own size`() = assertNotEquals(id(1080, 2400), id(1840, 2200))
}
