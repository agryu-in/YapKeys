// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * How a theme picture lies behind the keys. At [zoom] 1 it just covers the keyboard, below it leaves room at two sides.
 * [x] and [y] say which part is shown: 0 is the left or upper end, 1 the other one. So it works for every size of the keyboard.
 */
data class PictureFit(val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f) {
    /** where to draw a picture of the given size in an area of [width] x [height] */
    fun place(pictureWidth: Int, pictureHeight: Int, width: Float, height: Float): RectF {
        val cover = max(width / pictureWidth, height / pictureHeight)
        val scale = cover * zoom.coerceIn(minZoom(pictureWidth, pictureHeight, width, height), MAX_ZOOM)
        val left = x * (width - pictureWidth * scale)
        val top = y * (height - pictureHeight * scale)
        return RectF(left, top, left + pictureWidth * scale, top + pictureHeight * scale)
    }

    /** zoomed by [factor] around the point [centerX], [centerY] of the area, then moved */
    fun changed(factor: Float, centerX: Float, centerY: Float, moveX: Float, moveY: Float, pictureWidth: Int, pictureHeight: Int, width: Float, height: Float): PictureFit {
        val min = minZoom(pictureWidth, pictureHeight, width, height)
        val before = place(pictureWidth, pictureHeight, width, height)
        val zoomed = copy(zoom = (zoom.coerceIn(min, MAX_ZOOM) * factor).coerceIn(min, MAX_ZOOM))
        val after = zoomed.place(pictureWidth, pictureHeight, width, height)
        val scale = after.width() / before.width()
        return zoomed.copy(
            x = end(centerX - (centerX - before.left) * scale + moveX, width - after.width(), x),
            y = end(centerY - (centerY - before.top) * scale + moveY, height - after.height(), y),
        )
    }

    /** a picture that fits exactly in one direction cannot be moved in it */
    private fun end(start: Float, room: Float, old: Float) = if (abs(room) < 0.5f) old else (start / room).coerceIn(0f, 1f)

    override fun toString() = "$zoom;$x;$y"

    companion object {
        const val MAX_ZOOM = 6f

        /** the whole picture is visible */
        fun minZoom(pictureWidth: Int, pictureHeight: Int, width: Float, height: Float) =
            min(width / pictureWidth, height / pictureHeight) / max(width / pictureWidth, height / pictureHeight)

        fun parse(text: String?): PictureFit {
            val parts = text?.split(";")?.mapNotNull { it.toFloatOrNull()?.takeIf(Float::isFinite) }
            if (parts?.size != 3 || parts[0] <= 0) return PictureFit()
            return PictureFit(parts[0], parts[1].coerceIn(0f, 1f), parts[2].coerceIn(0f, 1f))
        }
    }
}
