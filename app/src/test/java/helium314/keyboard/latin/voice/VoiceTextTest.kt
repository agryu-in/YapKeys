// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoiceTextTest {
    @Test fun spaceOnlyWhereNeeded() {
        assertEquals("Hi.", withSpacing(null, "Hi."))
        assertEquals("Hi.", withSpacing("", "Hi."))
        assertEquals("Hi.", withSpacing(" ", "Hi."))
        assertEquals("Hi.", withSpacing("\n", "Hi."))
        assertEquals("Hi.", withSpacing("(", "Hi."))
        assertEquals(" Hi.", withSpacing(".", "Hi."))
        assertEquals(" Hi.", withSpacing("a", "Hi."))
    }

    @Test fun cutsInThePause() {
        val size = SAMPLE_RATE * 30
        val samples = FloatArray(size + 800) { if (it % 2 == 0) 0.5f else -0.5f }
        val pause = SAMPLE_RATE * 25 until SAMPLE_RATE * 25 + SAMPLE_RATE / 2
        for (i in pause) samples[i] = 0.001f
        assertTrue(quietestCut(samples, size, SAMPLE_RATE * 8) in pause)
    }

    @Test fun cutStaysInsideTheWindow() {
        val size = SAMPLE_RATE * 30
        val samples = FloatArray(size) { 0.5f }
        samples.fill(0f, 0, SAMPLE_RATE) // quieter, but before the window
        assertTrue(quietestCut(samples, size, SAMPLE_RATE * 8) in size - SAMPLE_RATE * 8..size)
    }

    @Test fun shortAudioIsNotCut() = assertEquals(100, quietestCut(FloatArray(100), 100, SAMPLE_RATE * 8))
}
