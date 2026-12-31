// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.latin.utils.PictureFit
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class PictureFitTest {
    private fun PictureFit.placed() = place(1000, 1000, 400f, 200f)
    private fun PictureFit.changed(factor: Float, moveX: Float = 0f, moveY: Float = 0f) = changed(factor, 100f, 50f, moveX, moveY, 1000, 1000, 400f, 200f)

    @Test fun `an untouched picture covers the keyboard with its middle`() {
        val r = PictureFit().placed()
        assertEquals(listOf(0f, -100f, 400f, 300f), listOf(r.left, r.top, r.right, r.bottom))
    }

    @Test fun `zooming keeps the point under the fingers and moving follows them`() {
        val zoomed = PictureFit().changed(2f)
        assertEquals(100f, zoomed.placed().left + 100f * 2, 0.01f)
        assertEquals(50f, zoomed.placed().top + 150f * 2, 0.01f)
        val moved = zoomed.changed(1f, 30f, -20f)
        assertEquals(zoomed.placed().left + 30, moved.placed().left, 0.01f)
        assertEquals(zoomed.placed().top - 20, moved.placed().top, 0.01f)
    }

    @Test fun `the picture never leaves the keyboard`() {
        val far = PictureFit().changed(3f, 9999f, -9999f).placed()
        assertEquals(0f, far.left, 0.01f)
        assertEquals(200f, far.bottom, 0.01f)
        val small = PictureFit().changed(0.01f, 9999f).placed()
        assertEquals(listOf(200f, 0f, 400f, 200f), listOf(small.left, small.top, small.right, small.bottom)) // all of it, at the right
    }

    @Test fun `it is kept as text`() {
        val fit = PictureFit(1.5f, 0.2f, 1f)
        assertEquals(fit, PictureFit.parse(fit.toString()))
        for (broken in listOf(null, "", "1;2", "NaN;0;0", "0;0;0")) assertEquals(PictureFit(), PictureFit.parse(broken))
        assertTrue(PictureFit.parse("2;-4;7").let { it.x == 0f && it.y == 1f })
    }
}
