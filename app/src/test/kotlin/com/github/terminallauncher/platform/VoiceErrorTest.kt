package com.github.terminallauncher.platform

import android.speech.SpeechRecognizer
import com.github.terminallauncher.core.VoiceError
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceErrorTest {
    @Test
    fun recognizerErrors_mapToWhatTheUserIsTold() {
        val expected = mapOf(
            SpeechRecognizer.ERROR_NO_MATCH to VoiceError.NOTHING_HEARD,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT to VoiceError.NOTHING_HEARD,
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED to VoiceError.NO_MODEL,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to VoiceError.NO_MODEL,
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to VoiceError.NO_PERMISSION,
            SpeechRecognizer.ERROR_NETWORK to VoiceError.NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT to VoiceError.NETWORK,
            SpeechRecognizer.ERROR_SERVER to VoiceError.NETWORK,
            SpeechRecognizer.ERROR_AUDIO to VoiceError.AUDIO,
            SpeechRecognizer.ERROR_CLIENT to VoiceError.SERVICE,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED to VoiceError.SERVICE,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY to VoiceError.SERVICE,
        )
        assertEquals(expected, expected.mapValues { (code, _) -> AndroidVoiceRecognizer.voiceError(code) })
    }
}
