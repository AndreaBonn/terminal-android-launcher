package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootSequenceTest {
    @Test
    fun lines_areThreeToFive() {
        assertTrue(BootSequence.LINES.size in 3..5)
    }

    @Test
    fun typed_atStart_isEmpty() {
        assertEquals(emptyList<String>(), BootSequence.typed(elapsedMs = 0))
    }

    @Test
    fun typed_within1500ms_isComplete() {
        assertEquals(BootSequence.LINES, BootSequence.typed(elapsedMs = 1_499))
        assertTrue(BootSequence.DURATION_MS < 1_500)
    }

    @Test
    fun typed_halfway_showsAPartialLastLine() {
        val half = BootSequence.typed(elapsedMs = BootSequence.DURATION_MS / 2)
        val shown = half.sumOf { it.length }
        val total = BootSequence.LINES.sumOf { it.length }
        assertTrue("$shown of $total", shown in 1 until total)
    }

    @Test
    fun avvio_siAndNo_switchTheSetting() {
        val settings = MemorySettings()
        val run = { line: String -> SettingsCommands.reply(CommandParser.parse(line), settings).lines.map { it.text } }
        assertEquals(listOf(Messages.bootSet(true)), run("avvio si"))
        assertTrue(settings.current.bootEffect)
        assertEquals(listOf(Messages.bootSet(false)), run("avvio no"))
        assertEquals(listOf(Messages.bootStatus(false)), run("avvio"))
        assertEquals(Command.Unknown("avvio forse"), CommandParser.parse("avvio forse"))
    }
}
