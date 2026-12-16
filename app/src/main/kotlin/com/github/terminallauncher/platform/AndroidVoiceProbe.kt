package com.github.terminallauncher.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import com.github.terminallauncher.core.ItalianModel
import com.github.terminallauncher.core.VoiceProbe
import com.github.terminallauncher.core.VoiceSupport

/**
 * Reads what speech recognition the phone offers. Asking whether Italian is installed on the device is
 * asynchronous (Android 13+), so [refresh] stores the answer and `voce` reads the last one.
 */
class AndroidVoiceProbe(private val context: Context) : VoiceProbe {
    @Volatile
    private var last: VoiceSupport? = null

    /** The recognizer of the check in flight; a newer refresh destroys it and ignores its late answer. */
    private var checking: SpeechRecognizer? = null

    override fun support(): VoiceSupport? = last

    /** Main thread only: SpeechRecognizer must be created there. */
    fun refresh() {
        val system = SpeechRecognizer.isRecognitionAvailable(context)
        val onDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkItalian(system)
        } else {
            last = VoiceSupport(onDevice, ItalianModel.UNKNOWN, system)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun checkItalian(system: Boolean) {
        checking?.destroy()
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        checking = recognizer
        recognizer.checkRecognitionSupport(italianIntent(), context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                val italian = ItalianModel.of(support.installedOnDeviceLanguages, support.pendingOnDeviceLanguages, support.supportedOnDeviceLanguages)
                finish(recognizer, VoiceSupport(onDevice = true, italian = italian, system = system))
            }

            override fun onError(error: Int) {
                Log.w(TAG, "on-device support check failed: error $error")
                finish(recognizer, VoiceSupport(onDevice = true, italian = ItalianModel.UNKNOWN, system = system))
            }
        })
    }

    private fun finish(recognizer: SpeechRecognizer, support: VoiceSupport) {
        if (recognizer !== checking) return
        last = support
        recognizer.destroy()
        checking = null
    }

    companion object {
        private const val TAG = "VoiceProbe"
        const val LANGUAGE = "it-IT"

        fun italianIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE)
    }
}
