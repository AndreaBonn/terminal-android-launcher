package com.github.terminallauncher.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.github.terminallauncher.core.Recognizer
import com.github.terminallauncher.core.VoiceError
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoiceRecognizer

/**
 * SpeechRecognizer behind VoiceRecognizer: on-device when VoiceSession asks for it, the system service
 * otherwise. Main thread only, as SpeechRecognizer requires. The recognizer is destroyed after its last callback,
 * on cancel and before a new start, so the mic is never left open.
 */
/** [hints]: words to favour, the app names first (core/VoiceHints); used from Android 13. */
class AndroidVoiceRecognizer(private val context: Context, private val hints: () -> List<String> = { emptyList() }) : VoiceRecognizer {
    private var current: SpeechRecognizer? = null
    private var currentEmit: ((VoiceEvent) -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    /** Kept alive until the service answers: destroying it at once drops the request before it is bound. */
    private var downloader: SpeechRecognizer? = null

    override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) {
        cancel()
        val speech = create(recognizer) ?: return onEvent(VoiceEvent.Failed(VoiceError.SERVICE))
        current = speech
        currentEmit = onEvent
        speech.setRecognitionListener(Listener(speech, onEvent))
        speech.startListening(listeningIntent())
    }

    /** A service that never answers after stop would leave the mic busy: the watchdog ends the session. */
    override fun stop() {
        val speech = current ?: return
        speech.stopListening()
        main.postDelayed({ if (speech === current) timeOut() }, RESULT_TIMEOUT_MS)
    }

    private fun timeOut() {
        val emit = currentEmit
        Log.w(TAG, "no result ${RESULT_TIMEOUT_MS}ms after stop: cancelled")
        cancel()
        emit?.invoke(VoiceEvent.Failed(VoiceError.SERVICE))
    }

    override fun cancel() {
        current?.let {
            it.cancel()
            it.destroy()
        }
        current = null
        currentEmit = null
    }

    override fun close() {
        cancel()
        downloader?.destroy()
        downloader = null
    }

    override fun downloadModel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        downloader?.destroy()
        val speech = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        downloader = speech
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // No listener before Android 14: the recognizer stays until the next download request
            return speech.triggerModelDownload(AndroidVoiceProbe.italianIntent())
        }
        speech.triggerModelDownload(AndroidVoiceProbe.italianIntent(), context.mainExecutor, object : ModelDownloadListener {
            override fun onProgress(completedPercent: Int) = Unit
            override fun onSuccess() = done()
            override fun onScheduled() = done()
            override fun onError(error: Int) {
                Log.w(TAG, "model download failed: error $error")
                done()
            }

            private fun done() {
                if (downloader === speech) downloader = null
                speech.destroy()
            }
        })
    }

    private fun listeningIntent(): Intent {
        val intent = AndroidVoiceProbe.italianIntent()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(hints()))
        }
        return intent
    }

    private fun create(recognizer: Recognizer): SpeechRecognizer? = when {
        recognizer == Recognizer.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer == Recognizer.SYSTEM -> SpeechRecognizer.createSpeechRecognizer(context)
        else -> null
    }

    /** Forwards the callbacks of [speech] only while it is the current session; a cancelled one stays silent. */
    private inner class Listener(private val speech: SpeechRecognizer, private val emit: (VoiceEvent) -> Unit) : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) = forward(VoiceEvent.Ready, last = false)

        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            forward(if (text.isBlank()) VoiceEvent.Failed(VoiceError.NOTHING_HEARD) else VoiceEvent.Heard(text), last = true)
        }

        override fun onError(error: Int) {
            Log.i(TAG, "recognizer error $error")
            forward(VoiceEvent.Failed(voiceError(error)), last = true)
        }

        private fun forward(event: VoiceEvent, last: Boolean) {
            if (speech !== current) return
            if (last) {
                speech.destroy()
                current = null
                currentEmit = null
            }
            emit(event)
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        private const val TAG = "VoiceRecognizer"
        private const val RESULT_TIMEOUT_MS = 10_000L

        /** SpeechRecognizer.ERROR_* to what the user is told; the language codes exist from Android 12. */
        fun voiceError(code: Int): VoiceError = when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceError.NOTHING_HEARD
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> VoiceError.NO_MODEL
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceError.NO_PERMISSION
            SpeechRecognizer.ERROR_AUDIO -> VoiceError.AUDIO
            // The system service sends the audio to a server; the on-device one never reports these
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> VoiceError.NETWORK
            else -> VoiceError.SERVICE
        }
    }
}
