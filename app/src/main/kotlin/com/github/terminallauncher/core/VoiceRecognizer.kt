package com.github.terminallauncher.core

/**
 * Runs the VoiceEffects of VoiceSession on a real recognizer (platform/AndroidVoiceRecognizer) and reports its
 * callbacks as VoiceEvents. One session at a time: [start] drops any previous one.
 */
interface VoiceRecognizer {
    fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit)

    /** Stop listening and deliver the result of what was said so far. */
    fun stop()

    /** Drop the session: no event follows. */
    fun cancel()

    fun downloadModel()

    /** The owner is going away: drop the session and anything else bound to the service. */
    fun close() = cancel()
}
