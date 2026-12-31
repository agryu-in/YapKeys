// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * Records the microphone until [stop] or [discard]. All callbacks come from the recording thread.
 * After [stop] the last one is [onChunk] with `last = true`, or [onError]. After [discard] the rest of the audio is dropped.
 */
class Recorder(
    private val onLevel: (Float) -> Unit,
    private val onChunk: (samples: FloatArray, last: Boolean) -> Unit,
    private val onError: () -> Unit,
) {
    @Volatile private var running = true
    @Volatile private var discarded = false

    fun start() { thread(name = "voice-recorder") { record() } }

    fun stop() { running = false }

    fun discard() {
        discarded = true
        running = false
    }

    @SuppressLint("MissingPermission") // checked by VoiceInput
    private fun record() {
        val block = SAMPLE_RATE / 20
        val format = AudioFormat.ENCODING_PCM_FLOAT
        val minBytes = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, format)
        val audio = try {
            // half a second of room, in bytes
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, format, maxOf(minBytes, SAMPLE_RATE * 2))
        } catch (_: IllegalArgumentException) {
            return onError()
        }
        try {
            if (audio.state != AudioRecord.STATE_INITIALIZED) return onError()
            audio.startRecording()
            if (audio.recordingState != AudioRecord.RECORDSTATE_RECORDING) return onError()
            val samples = FloatArray(MAX_CHUNK + block)
            var size = 0
            var heard = false
            while (running) {
                val n = audio.read(samples, size, block, AudioRecord.READ_BLOCKING)
                if (n < 0) return onError()
                var peak = 0f
                for (i in size until size + n) peak = maxOf(peak, abs(samples[i]))
                if (peak > 0f) heard = true
                onLevel(peak)
                size += n
                if (size >= MAX_CHUNK) {
                    val cut = quietestCut(samples, size, CUT_WINDOW)
                    onChunk(samples.copyOf(cut), false)
                    samples.copyInto(samples, 0, cut, size)
                    size -= cut
                }
            }
            if (discarded) return
            // Android delivers pure silence when the microphone is switched off or used by another app
            if (!heard && size >= SAMPLE_RATE / 2) onError() else onChunk(samples.copyOf(size), true)
        } catch (_: IllegalStateException) {
            onError()
        } finally {
            audio.release()
        }
    }

    companion object {
        // the model's memory use grows with the length of the audio
        private const val MAX_CHUNK = SAMPLE_RATE * 30
        private const val CUT_WINDOW = SAMPLE_RATE * 8
    }
}
