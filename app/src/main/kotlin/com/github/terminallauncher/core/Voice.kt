package com.github.terminallauncher.core

/** Which recognizer the mic uses: on the phone first, the system service only as fallback (evening answer S1). */
enum class Recognizer { ON_DEVICE, SYSTEM, NONE }

/** Whether the on-device recognizer has Italian; UNKNOWN below Android 13, which cannot ask, or when asking failed. */
enum class ItalianModel {
    INSTALLED, DOWNLOADABLE, MISSING, UNKNOWN;

    companion object {
        private const val ITALIAN = "it"

        /** From the language tags of android.speech.RecognitionSupport ("it-IT"; some services write "it_IT"). */
        fun of(installed: List<String>, pending: List<String>, supported: List<String>): ItalianModel = when {
            installed.any(::isItalian) -> INSTALLED
            (pending + supported).any(::isItalian) -> DOWNLOADABLE
            else -> MISSING
        }

        private fun isItalian(tag: String) = tag.split('-', '_').first().equals(ITALIAN, ignoreCase = true)
    }
}

/** What the phone offers for speech recognition, as platform/AndroidVoiceProbe last read it. */
data class VoiceSupport(val onDevice: Boolean, val italian: ItalianModel, val system: Boolean) {
    val recognizer: Recognizer
        get() = when {
            onDevice && italian != ItalianModel.MISSING -> Recognizer.ON_DEVICE
            system -> Recognizer.SYSTEM
            else -> Recognizer.NONE
        }
}

/** The last reading of the phone's speech support; null until the first check, which is asynchronous, ends. */
fun interface VoiceProbe {
    fun support(): VoiceSupport?
}

/** `voce`: says which recognizer the mic would use, and whether the audio can leave the phone. */
object VoiceCommands {
    fun reply(probe: VoiceProbe): Reply {
        val support = probe.support() ?: return Reply.text(Messages.VOICE_CHECKING)
        val line = when (support.recognizer) {
            Recognizer.ON_DEVICE -> when (support.italian) {
                ItalianModel.INSTALLED -> Messages.VOICE_ON_DEVICE
                ItalianModel.DOWNLOADABLE -> Messages.VOICE_ON_DEVICE_DOWNLOAD
                else -> Messages.VOICE_ON_DEVICE_UNCHECKED
            }
            Recognizer.SYSTEM -> Messages.VOICE_SYSTEM
            Recognizer.NONE -> if (support.onDevice) Messages.VOICE_NO_ITALIAN else Messages.VOICE_NONE
        }
        return Reply.text(line)
    }
}
