// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import com.k2fsa.sherpa.onnx.OfflineRecognizer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/** Runs the speech model on its own thread, one recording after the other. The model takes about 800 MB, so it is let go after a while without use. */
class SpeechEngine(private val modelDir: File) {
    private val executor = Executors.newSingleThreadScheduledExecutor()
    // both only used on the executor
    private var recognizer: OfflineRecognizer? = null
    private var unload: ScheduledFuture<*>? = null
    private var loadedVersion = 0L

    /** Loads the model while the user is still speaking. A failure shows up in [transcribe]. */
    fun preload() = executor.execute { runCatching { load() } }

    fun transcribe(samples: FloatArray, onResult: (Result<String>) -> Unit) {
        try {
            executor.execute { onResult(runCatching { recognize(samples) }) }
        } catch (_: RejectedExecutionException) {
            // closed while the recorder was still delivering, nobody waits for the result
        }
    }

    private fun recognize(samples: FloatArray): String {
        if (samples.size < MIN_SAMPLES) return ""
        val recognizer = load()
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            recognizer.decode(stream)
            return recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }

    fun close() {
        executor.execute { release() }
        executor.shutdown()
    }

    private fun load(): OfflineRecognizer {
        unload?.cancel(false)
        unload = executor.schedule(::release, IDLE_MINUTES, TimeUnit.MINUTES)
        val version = modelDir.lastModified()
        if (version != loadedVersion) release() // the user has installed another model
        return recognizer ?: VoiceModel.load(modelDir).also { recognizer = it; loadedVersion = version }
    }

    private fun release() {
        unload?.takeIf { executor.isShutdown }?.cancel(false) // or it keeps the thread alive
        recognizer?.release()
        recognizer = null
    }

    companion object {
        private const val IDLE_MINUTES = 5L
        private const val MIN_SAMPLES = SAMPLE_RATE * 3 / 10 // too short for a word
    }
}
