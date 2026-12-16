package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetAddTest {
    private class FakeHost(var allowed: Boolean, var configure: Boolean) : WidgetHost {
        val live = mutableSetOf<Int>()
        private var next = 1
        override fun providers() = listOf(WidgetProvider("Orologio", "clock/.Digital", 120))
        override fun allocate() = next++.also { live += it }
        override fun bindIfAllowed(id: Int, provider: String) = allowed
        override fun needsConfigure(id: Int) = configure
        override fun delete(id: Int) {
            live -= id
        }
        val uninstalled = mutableSetOf<String>()
        override fun isGone(slot: WidgetSlot) = slot.provider in uninstalled
        override fun hostedIds() = live.toSet()
    }

    private class MemoryWidgets(override var board: WidgetBoard = WidgetBoard(), var writable: Boolean = true) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return writable
        }
    }

    private val store = MemoryWidgets()

    private fun controller(host: WidgetHost) = WidgetController(host, store)

    @Test
    fun bindRefused_leavesNoAllocatedId() {
        val host = FakeHost(allowed = false, configure = false)
        val widgets = controller(host)
        val step = widgets.add("orologio") as WidgetStep.AskBind
        val done = widgets.onBindResult(step.appWidgetId, granted = false)
        assertEquals(WidgetStep.Failed(Messages.WIDGET_DENIED), done)
        assertTrue(host.live.isEmpty())
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun configureCancelled_freesTheId() {
        val host = FakeHost(allowed = true, configure = true)
        val widgets = controller(host)
        val step = widgets.add("orologio") as WidgetStep.AskConfigure
        assertEquals(WidgetStep.Failed(Messages.WIDGET_CANCELLED), widgets.onConfigureResult(step.appWidgetId, done = false))
        assertTrue(host.live.isEmpty())
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun success_addsTheSlot() {
        val host = FakeHost(allowed = false, configure = true)
        val widgets = controller(host)
        val bind = widgets.add("orologio") as WidgetStep.AskBind
        val configure = widgets.onBindResult(bind.appWidgetId, granted = true) as WidgetStep.AskConfigure
        val done = widgets.onConfigureResult(configure.appWidgetId, done = true)
        assertTrue(done is WidgetStep.Done)
        assertEquals(listOf(WidgetSlot(bind.appWidgetId, "clock/.Digital", 120)), store.board.slots)
    }

    @Test
    fun unknownProvider_listsTheAvailableOnes() {
        val step = controller(FakeHost(allowed = true, configure = false)).add("meteo") as WidgetStep.Failed
        assertTrue(step.line.startsWith(Messages.widgetNotFound("meteo")))
    }

    @Test
    fun remove_deletesTheHostId() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        assertEquals(1, store.board.slots.size)
        assertEquals(setOf(1), host.live)
        widgets.remove(1)
        assertTrue(host.live.isEmpty())
        assertTrue(store.board.slots.isEmpty())
    }

    /** Walk M2 trace add -> diskFull -> remove1: the slot still on disk must not come back with a deleted id. */
    @Test
    fun remove_whenTheBoardCannotBeSaved_keepsTheIdAndWarns() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        store.writable = false
        val step = widgets.remove(1)
        assertEquals(WidgetStep.Done("${Messages.widgetRemoved(1)}; ${Messages.NOT_SAVED}"), step)
        assertEquals(setOf(1), host.live)
    }

    /** Walk M2 trace add -> diskFull -> remove1 -> purge: widgets.json still uses the id, so it is no orphan. */
    @Test
    fun purge_afterAnUnsavedRemove_keepsTheIdTheFileStillUses() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        store.writable = false
        widgets.remove(1)
        assertEquals(emptyList<String>(), widgets.prune())
        assertEquals(WidgetStep.Done(Messages.widgetsPurged(0)), widgets.purgeOrphans())
        assertEquals(setOf(1), host.live)
    }

    /** Walk M2 trace diskFull -> add -> remove1: the slot never reached widgets.json, so its id goes at once. */
    @Test
    fun remove_ofASlotNeverSaved_deletesItsIdAtOnce() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        store.writable = false
        widgets.add("orologio")
        widgets.remove(1)
        assertTrue(host.live.isEmpty())
    }

    @Test
    fun unsavedRemove_isCompletedByTheNextSave() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        store.writable = false
        widgets.remove(1)
        store.writable = true
        widgets.add("orologio")
        assertEquals(setOf(2), host.live)
        assertEquals(listOf(2), store.board.slots.map { it.appWidgetId })
    }

    @Test
    fun prune_dropsWidgetsNoLongerBound_andSaysWhich() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        host.uninstalled += "clock/.Digital"
        assertEquals(listOf(Messages.widgetGone("clock/.Digital")), widgets.prune())
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun prune_keepsBoundWidgets() {
        val widgets = controller(FakeHost(allowed = true, configure = false))
        widgets.add("orologio")
        assertTrue(widgets.prune().isEmpty())
        assertEquals(1, store.board.slots.size)
    }

    @Test
    fun prune_newOrphanAfterAReport_isReportedWithTheNewCount() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        host.allocate()
        widgets.prune()
        host.allocate()

        assertEquals(listOf("widget fuori dal pannello: 2 (scrivi \"widget pulisci\" per eliminarli)"), widgets.prune())
    }

    @Test
    fun prune_afterPurge_reportsAFreshOrphanAgain() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        host.allocate()
        widgets.prune()
        widgets.purgeOrphans()
        host.allocate()

        assertEquals(listOf("widget fuori dal pannello: 1 (scrivi \"widget pulisci\" per eliminarli)"), widgets.prune())
    }

    @Test
    fun prune_goneWidgetAndOrphanTogether_reportsBoth() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        host.uninstalled += "clock/.Digital"
        host.allocate()

        assertEquals(
            listOf("widget tolto: clock non è più installata", "widget fuori dal pannello: 1 (scrivi \"widget pulisci\" per eliminarli)"),
            widgets.prune(),
        )
    }

    @Test
    fun add_whenStorageFails_saysTheWidgetIsNotSaved() {
        store.writable = false
        val step = controller(FakeHost(allowed = true, configure = false)).add("orologio") as WidgetStep.Done
        assertTrue(step.line, step.line.contains(Messages.NOT_SAVED))
    }

    @Test
    fun providersWithTheSameLabel_areTellApartByPackage() {
        val host = object : WidgetHost by FakeHost(allowed = true, configure = false) {
            override fun providers() = listOf(
                WidgetProvider("Orologio", "a.clock/.W", 100),
                WidgetProvider("Orologio", "b.clock/.W", 100),
            )
        }
        val step = controller(host).add("orologio (b.clock/.W)")
        assertTrue(step.toString(), step is WidgetStep.Done)
        assertEquals("b.clock/.W", store.board.slots.single().provider)
    }

    @Test
    fun prune_whileBindScreenIsOpen_keepsThePendingId() {
        val host = FakeHost(allowed = false, configure = false)
        val widgets = controller(host)
        val step = widgets.add("orologio") as WidgetStep.AskBind

        widgets.prune()

        assertTrue(step.appWidgetId in host.live)
        assertEquals(WidgetStep.Done("widget aggiunto: Orologio"), widgets.onBindResult(step.appWidgetId, granted = true))
    }

    @Test
    fun prune_idStillShowingAWidget_isKeptUntilConfirmed() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        val orphan = host.allocate()

        val lines = widgets.prune()

        assertEquals(listOf("widget fuori dal pannello: 1 (scrivi \"widget pulisci\" per eliminarli)"), lines)
        assertTrue(orphan in host.live)
    }

    @Test
    fun prune_sameOrphansTwice_reportsThemOnce() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        host.allocate()
        widgets.prune()

        assertEquals(emptyList<String>(), widgets.prune())
    }

    @Test
    fun purgeOrphans_deletesTheBoundIdsNoSlotUses() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        val orphan = host.allocate()

        val step = widgets.purgeOrphans()

        assertEquals(WidgetStep.Done("widget eliminati: 1"), step)
        assertEquals(setOf(store.board.slots.single().appWidgetId), host.live)
        assertTrue(orphan !in host.live)
    }

    @Test
    fun prune_whenTheBoardCannotBeSaved_saysWhichWidgetWentAndKeepsItsId() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        val id = store.board.slots.single().appWidgetId
        host.uninstalled += "clock/.Digital"
        store.writable = false

        val lines = widgets.prune()

        assertEquals(listOf("${Messages.widgetGone("clock/.Digital")}; ${Messages.NOT_SAVED}"), lines)
        assertTrue(id in host.live)
        assertEquals(emptyList<String>(), widgets.prune()) // widgets.json still holds the slot: its id is in use
        widgets.purgeOrphans()
        assertTrue(id in host.live)
    }

    @Test
    fun prune_unsavedDrop_isCompletedByTheNextSave() {
        val host = FakeHost(allowed = true, configure = false)
        val widgets = controller(host)
        widgets.add("orologio")
        val id = store.board.slots.single().appWidgetId
        host.uninstalled += "clock/.Digital"
        store.writable = false
        widgets.prune()
        store.writable = true
        widgets.add("orologio")

        assertTrue(id !in host.live)
    }

    @Test
    fun purgeOrphans_keepsTheIdOfAnAddInProgress() {
        val host = FakeHost(allowed = false, configure = false)
        val widgets = controller(host)
        val step = widgets.add("orologio") as WidgetStep.AskBind

        widgets.purgeOrphans()

        assertTrue(step.appWidgetId in host.live)
        assertEquals(WidgetStep.Done("widget aggiunto: Orologio"), widgets.onBindResult(step.appWidgetId, granted = true))
    }
}
