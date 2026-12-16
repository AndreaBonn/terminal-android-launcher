package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandTest {
    private fun reply(support: VoiceSupport?) = VoiceCommands.reply { support }.lines.map { it.text }

    @Test
    fun voce_parses_andRejectsArguments() {
        assertEquals(Command.Voice, CommandParser.parse("voce"))
        assertEquals(Command.Voice, CommandParser.parse("VOCE"))
        assertEquals(Command.Unknown("voce prova"), CommandParser.parse("voce prova"))
    }

    @Test
    fun voce_isACommandWord_forCompletion() {
        assertEquals(true, CommandNames.VOICE in CommandNames.ALL)
    }

    @Test
    fun onDevice_withItalianInstalled_saysTheAudioStaysOnThePhone() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true)
        assertEquals(Recognizer.ON_DEVICE, support.recognizer)
        assertEquals(listOf(Messages.VOICE_ON_DEVICE), reply(support))
    }

    @Test
    fun onDevice_withItalianToDownload_saysItDownloadsAtFirstUse() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.DOWNLOADABLE, system = false)
        assertEquals(Recognizer.ON_DEVICE, support.recognizer)
        assertEquals(listOf(Messages.VOICE_ON_DEVICE_DOWNLOAD), reply(support))
    }

    @Test
    fun onDevice_onAnAndroidThatCannotTellTheLanguage_saysSo() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.UNKNOWN, system = false)
        assertEquals(Recognizer.ON_DEVICE, support.recognizer)
        assertEquals(listOf(Messages.VOICE_ON_DEVICE_UNCHECKED), reply(support))
    }

    /** Evening answer S1: on-device first, the system service as fallback, saying the audio can leave the phone. */
    @Test
    fun noItalianOnDevice_fallsBackToTheSystemService_andWarns() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.MISSING, system = true)
        assertEquals(Recognizer.SYSTEM, support.recognizer)
        assertEquals(listOf(Messages.VOICE_SYSTEM), reply(support))
    }

    @Test
    fun noOnDevice_fallsBackToTheSystemService() {
        assertEquals(Recognizer.SYSTEM, VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = true).recognizer)
    }

    @Test
    fun nothingAvailable_saysThereIsNoVoiceInput() {
        val support = VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = false)
        assertEquals(Recognizer.NONE, support.recognizer)
        assertEquals(listOf(Messages.VOICE_NONE), reply(support))
    }

    @Test
    fun italianModel_readsTheLanguageTagsTheRecognizerReports() {
        assertEquals(ItalianModel.INSTALLED, ItalianModel.of(installed = listOf("en-US", "it-IT"), pending = emptyList(), supported = emptyList()))
        assertEquals(ItalianModel.DOWNLOADABLE, ItalianModel.of(installed = listOf("en-US"), pending = listOf("it-IT"), supported = emptyList()))
        assertEquals(ItalianModel.DOWNLOADABLE, ItalianModel.of(installed = emptyList(), pending = emptyList(), supported = listOf("it_IT")))
        assertEquals(ItalianModel.MISSING, ItalianModel.of(installed = listOf("en-US", "iw-IL"), pending = emptyList(), supported = listOf("de-DE")))
    }

    @Test
    fun onDeviceWithoutItalian_andNoSystemService_saysItalianIsMissing() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.MISSING, system = false)
        assertEquals(listOf(Messages.VOICE_NO_ITALIAN), reply(support))
    }

    @Test
    fun voce_reachesTheProbeThroughTheDispatcher() {
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = false)
        val dispatcher = Dispatcher(
            apps = { emptyList() },
            services = Services({ TerminalLine(it.label) }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
                NoShortcuts, NoWidgets.controller(), { true }, voice = { support }),
        )
        assertEquals(listOf(Messages.VOICE_ON_DEVICE), dispatcher.handle("voce", emptyList()).lines.map { it.text })
    }

    @Test
    fun beforeTheFirstCheckEnds_asksToRetry() {
        assertEquals(listOf(Messages.VOICE_CHECKING), reply(null))
    }
}
