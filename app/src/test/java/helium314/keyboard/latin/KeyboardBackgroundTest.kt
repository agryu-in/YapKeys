// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.view.View.MeasureSpec
import android.widget.LinearLayout
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.DefaultColors
import helium314.keyboard.latin.common.seeThroughKey
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class KeyboardBackgroundTest {
    @Test fun `a keyboard with a picture gets lower again after the higher floating keyboard`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val picture = BitmapDrawable(ctx.resources, createBitmap(300, 300).apply { eraseColor(Color.RED) })
        val colors = DefaultColors(KeyboardTheme.STYLE_MATERIAL, true, 1, 2, 3, 4, 5, 6, 7, keyboardBackground = picture)
        val keys = View(ctx)
        val frame = LinearLayout(ctx).apply { addView(keys, 100, 790) }
        fun layout(width: Int, height: Int): Int {
            keys.layoutParams = LinearLayout.LayoutParams(width, height)
            frame.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(2400, MeasureSpec.AT_MOST))
            frame.layout(0, 0, frame.measuredWidth, frame.measuredHeight)
            frame.draw(Canvas(createBitmap(width, frame.height, Bitmap.Config.ARGB_8888)))
            return frame.height
        }
        layout(1067, 790)
        colors.setBackground(frame, ColorType.MAIN_BACKGROUND)
        assertEquals(790, layout(1067, 790))
        assertEquals(680, layout(3392, 680))
        assertEquals(790, layout(1067, 790))
    }

    @Test fun `a pressed key is visible even if the keys are fully see-through`() {
        val key = seeThroughKey(Color.rgb(20, 0, 0), Color.WHITE, 0)
        val pressed = key.getColorForState(intArrayOf(android.R.attr.state_pressed), 0)
        assertEquals(0, Color.alpha(key.getColorForState(intArrayOf(), -1)))
        assertTrue(Color.alpha(pressed) >= 150)
        assertTrue(Color.red(pressed) > 60) // lighter than the dark key
    }
}
