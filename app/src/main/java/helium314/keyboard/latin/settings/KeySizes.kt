// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.content.res.Resources
import helium314.keyboard.latin.R
import kotlin.math.min
import kotlin.math.sqrt

/** The settings hold the size of a key; the layout code wants the height of the whole keyboard and a scale for the letters. */
object KeySizes {
    /** a letter never gets larger than this part of its key */
    private const val MAX_LETTER = 0.6f

    /** @param paddings above and below the keys, as a fraction of the keyboard height */
    @JvmStatic
    fun keyboardHeight(key: Float, gap: Float, rows: Int, paddings: Float) = ((key + gap) * rows - gap) / (1 - paddings)

    /** A screen that was just closed has the size 0 for a moment. A keyboard without a size cannot be made, so that is no limit. */
    @JvmStatic
    fun atMost(size: Float, limit: Float) = if (limit > 0) min(size, limit) else size

    /** reverse of [keyboardHeight] */
    @JvmStatic
    fun keyHeight(keyboard: Float, gap: Float, rows: Int, paddings: Float) = (keyboard * (1 - paddings) + gap) / rows - gap

    /** KeyboardView draws a letter with the height key * ratio / sqrt(heightScale) * the scale returned here */
    @JvmStatic
    fun letterScale(letter: Float, key: Float, heightScale: Float, ratio: Float): Float =
        if (key <= 0) 1f else min(letter, key * MAX_LETTER) / (key * ratio) * sqrt(heightScale)

    @JvmStatic
    fun paddings(res: Resources, bottomScale: Float) = res.getFraction(R.fraction.config_keyboard_top_padding_holo, 1, 1) +
            res.getFraction(R.fraction.config_keyboard_bottom_padding_holo, 1, 1) * bottomScale

    @JvmStatic
    fun rows(numberRow: Boolean) = if (numberRow) 5 else 4
}
