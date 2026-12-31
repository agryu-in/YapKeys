// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.Manifest
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.children
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.permissions.PermissionsUtil
import helium314.keyboard.latin.utils.Log

/** What the microphone key does: record, recognize on the device, type the text. Only used on the main thread. */
class VoiceInput(private val ime: LatinIME) {
    private enum class State { IDLE, RECORDING, RECOGNIZING, MESSAGE }

    private val handler = Handler(Looper.getMainLooper())
    private var state = State.IDLE
    private var recorder: Recorder? = null
    private var engine: SpeechEngine? = null
    private var strip: VoiceStrip? = null
    private var stripVisibilityBefore = View.VISIBLE
    private var session = 0 // results of an older session are dropped
    private var typed = false

    fun toggle() {
        when (state) {
            State.RECORDING -> finish()
            State.RECOGNIZING -> {}
            State.IDLE, State.MESSAGE -> start()
        }
    }

    /** Stops without typing anything more. */
    fun cancel() {
        if (state == State.IDLE) return
        session++
        recorder?.discard()
        recorder = null
        state = State.IDLE
        handler.removeCallbacksAndMessages(null)
        hideStrip()
    }

    fun destroy() {
        cancel()
        engine?.close()
        engine = null
    }

    /** The keyboard's views were created anew, e.g. after turning the screen. */
    fun onNewInputView() {
        if (state == State.MESSAGE) return cancel()
        if (state == State.IDLE) return
        strip = null
        showStrip()
    }

    private fun start() {
        if (!PermissionsUtil.checkAllPermissionsGranted(ime, Manifest.permission.RECORD_AUDIO) || !VoiceModel.isInstalled(ime)) {
            ime.launchVoiceSettings()
            return
        }
        cancel()
        val current = ++session
        typed = false
        val engine = engine ?: SpeechEngine(VoiceModel.dir(ime)).also { engine = it }
        engine.preload()
        state = State.RECORDING
        showStrip()
        recorder = Recorder(
            onLevel = { peak -> post(current) { strip?.setLevel(peak) } },
            onChunk = { samples, last -> engine.transcribe(samples) { result -> post(current) { onResult(result, last) } } },
            onError = { post(current) { showMessage(R.string.voice_no_microphone) } },
        ).also { it.start() }
    }

    private fun finish() {
        recorder?.stop()
        recorder = null
        state = State.RECOGNIZING
        showStrip()
    }

    private fun onResult(result: Result<String>, last: Boolean) {
        val text = result.getOrElse {
            Log.e(TAG, "speech recognition failed", it)
            return showMessage(R.string.voice_failed)
        }
        if (text.isNotEmpty()) {
            typed = true
            ime.onVoiceText(text)
        }
        if (!last) return
        if (typed) cancel() else showMessage(R.string.voice_nothing_heard)
    }

    private fun showMessage(message: Int) {
        cancel()
        state = State.MESSAGE
        showStrip(message)
        val current = session
        handler.postDelayed({ if (current == session) cancel() }, MESSAGE_MILLIS)
    }

    private fun post(forSession: Int, action: () -> Unit) {
        handler.post { if (forSession == session) action() }
    }

    private fun showStrip(message: Int = if (state == State.RECORDING) R.string.voice_listening else R.string.voice_recognizing) {
        val view = strip ?: run {
            val container: FrameLayout = ime.stripContainer ?: return
            stripVisibilityBefore = container.visibility
            container.visibility = View.VISIBLE // hidden if the user has turned off the toolbar
            VoiceStrip(container.context, ::cancel, ::finish).also {
                container.addView(it, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                strip = it
                // it is see-through over a picture. Visibility would be set back whenever the keyboard changes.
                container.children.forEach { child -> child.alpha = if (child === it) 1f else 0f }
            }
        }
        view.setStatus(message, state == State.RECORDING)
    }

    private fun hideStrip() {
        val container = strip?.parent as? ViewGroup
        container?.removeView(strip)
        container?.children?.forEach { it.alpha = 1f }
        container?.visibility = stripVisibilityBefore
        strip = null
    }

    companion object {
        private const val TAG = "VoiceInput"
        private const val MESSAGE_MILLIS = 2500L
    }
}
