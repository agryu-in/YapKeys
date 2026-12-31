// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import kotlin.math.abs

const val SAMPLE_RATE = 16000

/** [text] with a space in front if it would otherwise stick to the text [before] the cursor. */
fun withSpacing(before: CharSequence?, text: String): String {
    val last = before?.lastOrNull() ?: return text
    return if (last.isWhitespace() || last in "([{\"'“‘/@#-") text else " $text"
}

/** Where to cut the first [size] of [samples]: the middle of the quietest 100 ms in the last [window] samples, so that no word is split. */
fun quietestCut(samples: FloatArray, size: Int, window: Int): Int {
    val step = SAMPLE_RATE / 10
    var best = size
    var bestLoudness = Float.MAX_VALUE
    var start = maxOf(0, size - window)
    while (start + step <= size) {
        var loudness = 0f
        for (i in start until start + step) loudness += abs(samples[i])
        if (loudness < bestLoudness) {
            bestLoudness = loudness
            best = start + step / 2
        }
        start += step
    }
    return best
}
