package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCommandTest {
    private class FakeWallpaper(var allowed: Boolean = true, var works: Boolean = true, var own: Boolean = true) : LockWallpaperControl {
        var sets = 0
        var clears = 0
        override fun isAllowed() = allowed
        override fun isOwn() = own
        override fun setLock(): Boolean { sets++; return works }
        override fun clearLock(): Boolean { clears++; return works }
    }

    private val wallpaper = FakeWallpaper()

    /** The command answers at once with a background effect; its work is the part that touches the wallpaper. */
    private fun reply(line: String, control: LockWallpaperControl = wallpaper): Reply {
        val first = Dispatcher(
            apps = { emptyList() },
            services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
                NoShortcuts, NoWidgets.controller(), { true }, lockWallpaper = control),
        ).handle(line, emptyList())
        return (first.effect as? UiEffect.Background)?.work?.invoke() ?: first
    }

    private fun texts(result: Reply) = result.lines.map { it.text }

    @Test fun parse_sfondo_takesBloccoConfermaAndRipristina_andNothingElse() {
        assertEquals(Command.Wallpaper(null), CommandParser.parse("sfondo"))
        assertEquals(Command.Wallpaper(WallpaperAction.LOCK), CommandParser.parse("sfondo blocco"))
        assertEquals(Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED), CommandParser.parse("sfondo Blocco CONFERMA"))
        assertEquals(Command.Wallpaper(WallpaperAction.RESTORE), CommandParser.parse("SFONDO Ripristina"))
        assertEquals(Command.Unknown("sfondo home"), CommandParser.parse("sfondo home"))
        assertEquals(Command.Unknown("sfondo blocco x"), CommandParser.parse("sfondo blocco x"))
        assertEquals(Command.Unknown("sfondo conferma"), CommandParser.parse("sfondo conferma"))
        assertEquals(Command.Unknown("sfondo ripristina conferma"), CommandParser.parse("sfondo ripristina conferma"))
    }

    @Test fun sfondo_alone_isAMenuOfTheTwoActions_atOnce_andTouchesNothing() {
        val result = Dispatcher({ emptyList() }, Services({ TerminalLine("") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }, lockWallpaper = wallpaper)).handle("sfondo", emptyList())
        assertEquals(listOf("tocca una riga e conferma con Invio, o scrivi sfondo <scelta>", "1  blocco [conferma]", "2  ripristina"), texts(result))
        // Both change the lock screen, so a tap only fills the prompt (D4, D8)
        assertEquals(LineAction("sfondo blocco ", false, "blocco"), result.lines[1].action)
        assertEquals(LineAction("sfondo ripristina", false, "ripristina"), result.lines[2].action)
        assertEquals(null, result.effect)
        assertEquals(0, wallpaper.sets + wallpaper.clears)
    }

    @Test fun sfondoBlocco_doesItsWorkInTheBackground_notWhileTheLineIsHandled() {
        val first = Dispatcher({ emptyList() }, Services({ TerminalLine("") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }, lockWallpaper = wallpaper)).handle("sfondo blocco", emptyList())
        assertTrue(first.effect is UiEffect.Background)
        assertEquals(0, wallpaper.sets)
        (first.effect as UiEffect.Background).work()
        assertEquals(1, wallpaper.sets)
    }

    @Test fun sfondoBlocco_overOurOwnPicture_writesWithoutAsking() {
        wallpaper.own = true
        val result = reply("sfondo blocco")
        assertEquals(1, wallpaper.sets)
        assertEquals(listOf("sfondo del blocco schermo impostato, la Home non cambia"), texts(result))
        assertEquals(LineKind.OUTPUT, result.lines.single().kind)
    }

    @Test fun sfondoBlocco_overAPictureThePersonChose_asksFirst_andWritesNothing() {
        wallpaper.own = false
        val result = reply("sfondo blocco")
        assertEquals(0, wallpaper.sets)
        assertEquals(
            listOf("il tuo sfondo di blocco attuale verrà sostituito e non si potrà recuperare: sfondo blocco conferma"),
            texts(result),
        )
    }

    @Test fun sfondoBloccoConferma_writesOverAPictureThePersonChose() {
        wallpaper.own = false
        val result = reply("sfondo blocco conferma")
        assertEquals(1, wallpaper.sets)
        assertEquals(listOf("sfondo del blocco schermo impostato, la Home non cambia"), texts(result))
    }

    @Test fun sfondoBlocco_whenTheSystemRefuses_isAnError() {
        wallpaper.works = false
        val result = reply("sfondo blocco")
        assertEquals(listOf("impossibile impostare lo sfondo del blocco schermo"), texts(result))
        assertEquals(LineKind.ERROR, result.lines.single().kind)
    }

    @Test fun sfondoRipristina_overOurOwnPicture_clearsIt_andSaysThePreviousOneIsGone() {
        val result = reply("sfondo ripristina")
        assertEquals(1, wallpaper.clears)
        assertEquals(0, wallpaper.sets)
        assertEquals(listOf("torna lo sfondo della Home; quello di prima non si recupera"), texts(result))
        assertEquals(LineKind.OUTPUT, result.lines.single().kind)
    }

    @Test fun sfondoRipristina_overAPictureThePersonChose_doesNotTouchIt() {
        wallpaper.own = false
        val result = reply("sfondo ripristina")
        assertEquals(0, wallpaper.clears)
        assertEquals(listOf("lo sfondo di blocco non è di Terminal Launcher: non lo tocco"), texts(result))
    }

    @Test fun sfondoRipristina_whenTheSystemRefuses_isAnError() {
        wallpaper.works = false
        assertEquals(LineKind.ERROR, reply("sfondo ripristina").lines.single().kind)
    }

    @Test fun policyForbidsIt_everyWordSaysWithoutTouchingTheWallpaper() {
        wallpaper.allowed = false
        for (line in listOf("sfondo blocco", "sfondo blocco conferma", "sfondo ripristina")) {
            val result = reply(line)
            assertEquals(listOf("il sistema non consente di cambiare lo sfondo"), texts(result))
            assertEquals(LineKind.ERROR, result.lines.single().kind)
        }
        assertEquals(0, wallpaper.sets + wallpaper.clears)
    }

    @Test fun withoutAWallpaperService_theCommandSaysNoInsteadOfCrashing() {
        assertEquals(LineKind.ERROR, reply("sfondo blocco", LockWallpaperControl.None).lines.single().kind)
    }

    @Test fun aiuto_listsSfondo() {
        val page = reply("aiuto sfondo").lines.map { it.text }
        assertTrue(page.any { it.contains("sfondo blocco") })
        assertTrue(page.any { it.contains("sfondo ripristina") })
    }
}
