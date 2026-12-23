package com.github.terminallauncher.core

/**
 * An installed widget provider: label to type, flattened component, default height, the label of the app that
 * ships it and its default size in launcher grid cells ("4x2"); [limits] holds what it
 * declares about resizing (null when unknown). [defaultSpan] is the size the add flow saves: when a host does not
 * declare one it is full width and as many rows as [heightDp] covers.
 */
data class WidgetProvider(
    val label: String,
    val component: String,
    val heightDp: Int,
    val appLabel: String = "",
    val cells: String = "",
    val limits: SizeLimits? = null,
    val defaultSpan: CellSpan = GridSpec().let { grid ->
        CellSpan(grid.columns, WidgetCells.fromDp(heightDp.toFloat()).coerceAtMost(grid.rows))
    },
)

/** The AppWidget calls the add flow needs (platform/SystemWidgetHost through an adapter, fakes in tests). */
interface WidgetHost {
    fun providers(): List<WidgetProvider>
    fun allocate(): Int
    fun bindIfAllowed(id: Int, provider: String): Boolean
    fun needsConfigure(id: Int): Boolean
    fun delete(id: Int)

    /** True once the widget's app is uninstalled (not merely updating, when the system briefly forgets it). */
    fun isGone(slot: WidgetSlot): Boolean

    /** Every id the system has allocated to this host, including ids no slot uses. */
    fun hostedIds(): Set<Int>
}

interface WidgetStore {
    val board: WidgetBoard
    fun save(board: WidgetBoard): Boolean
}

/** Where the add flow stands: done, failed, or waiting for a system screen (bind permission, configuration). */
sealed interface WidgetStep {
    data class Done(val line: String) : WidgetStep

    /** [choices]: the entries to list under the error so the user can pick one by number (empty: no list). */
    data class Failed(val line: String, val choices: List<CatalogEntry> = emptyList()) : WidgetStep
    data class AskBind(val appWidgetId: Int, val provider: String) : WidgetStep
    data class AskConfigure(val appWidgetId: Int) : WidgetStep
}

/**
 * `widget aggiungi` as a small state machine: allocate an id, bind it (asking the user if needed), configure it
 * if the provider wants, then add it to the board. Any refusal or cancel deletes the id, so none is leaked.
 */
class WidgetController(private val host: WidgetHost, private val store: WidgetStore) {
    private val pending = mutableMapOf<Int, CatalogEntry>()
    private var reportedOrphans = emptySet<Int>()

    // Ids of removed slots whose board could not be saved: widgets.json still uses them, so they are no orphans
    private val unsavedRemovals = mutableSetOf<Int>()

    // Ids of the board last written to widgets.json (the board is loaded from it when this controller is built)
    private var savedIds = store.board.slots.map { it.appWidgetId }.toSet()

    /** The numbered widget list as it is now: a number is only valid for the list it was read from. */
    fun catalog(): WidgetCatalog = WidgetCatalog(host.providers())

    /**
     * What each panel row calls its widget, in board order: the catalog name with its app ("Meteo (Google)", with
     * the size when the app has two of that name), never a class name. Providers are read once for the whole list.
     */
    fun slotLabels(): List<String> {
        val names = WidgetCatalog(host.providers()).entries.associate { it.provider.component to it.fullName }
        return board.slots.map { names[it.provider] ?: Messages.widgetUninstalled(it.provider.substringBefore('/')) }
    }

    val board: WidgetBoard
        get() = store.board

    /** Adds the widget typed as [name]; a name that matches none or several fails with the entries to pick from. */
    fun add(name: String): WidgetStep {
        val entries = catalog().entries
        val asApps = entries.map { AppEntry(it.name, it.provider.component, it.provider.component, 0) }
        val matches = AppMatcher.match(name, asApps)
        val chosen = matches.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: matches.singleOrNull()
        if (chosen != null) return addEntry(entries[asApps.indexOf(chosen.entry)])
        if (matches.isEmpty()) return WidgetStep.Failed(Messages.widgetNotFound(name), entries)
        val candidates = matches.map { entries[asApps.indexOf(it.entry)] }.sortedBy { it.number }
        return WidgetStep.Failed(Messages.widgetAmbiguous(name), candidates)
    }

    /** Starts the add flow for [entry], taken from [catalog] just now. */
    fun addEntry(entry: CatalogEntry): WidgetStep {
        val id = host.allocate()
        pending[id] = entry
        return if (host.bindIfAllowed(id, entry.provider.component)) afterBind(id) else WidgetStep.AskBind(id, entry.provider.component)
    }

    fun onBindResult(appWidgetId: Int, granted: Boolean): WidgetStep =
        if (granted) afterBind(appWidgetId) else abandon(appWidgetId, Messages.WIDGET_DENIED)

    fun onConfigureResult(appWidgetId: Int, done: Boolean): WidgetStep =
        if (done) commit(appWidgetId) else abandon(appWidgetId, Messages.WIDGET_CANCELLED)

    /**
     * Drops the widgets whose app is gone and reports, once per change, the ids no slot uses. Those are never
     * deleted here: a damaged widgets.json empties the board, and the system cannot tell a widget whose app is
     * updating from an id left by an interrupted add, so only purgeOrphans() deletes them, at the user's word.
     * A gone widget's id is deleted only once the board without it is saved: otherwise it would come back from
     * disk at the next start with its id already deleted. After a failed save the drop waits, as an unsaved
     * removal does, for the next save, and the user reads that it holds only until a restart.
     */
    fun prune(): List<String> {
        val slots = store.board.slots
        val gone = slots.filter(host::isGone)
        val saved = gone.isEmpty() || save(WidgetBoard(slots - gone.toSet()))
        gone.forEach { if (saved || it.appWidgetId !in savedIds) host.delete(it.appWidgetId) else unsavedRemovals += it.appWidgetId }
        val orphans = orphans(slots - gone.toSet())
        val report = orphans.takeIf { it.isNotEmpty() && it != reportedOrphans }
        reportedOrphans = orphans
        val goneLines = gone.map { if (saved) Messages.widgetGone(it.provider) else "${Messages.widgetGone(it.provider)}; ${Messages.NOT_SAVED}" }
        return goneLines + listOfNotNull(report?.let { Messages.widgetOrphans(it.size) })
    }

    /** `widget pulisci`: deletes the ids that show a widget no slot uses. */
    fun purgeOrphans(): WidgetStep {
        val orphans = orphans(store.board.slots)
        orphans.forEach(host::delete)
        reportedOrphans = emptySet()
        return WidgetStep.Done(Messages.widgetsPurged(orphans.size))
    }

    private fun orphans(kept: List<WidgetSlot>): Set<Int> =
        host.hostedIds() - kept.map { it.appWidgetId }.toSet() - pending.keys - unsavedRemovals

    fun remove(number: Int): WidgetStep = when (val removal = store.board.remove(number)) {
        WidgetRemoval.OutOfRange -> WidgetStep.Failed(Messages.widgetOutOfRange(number, store.board.slots.size))
        is WidgetRemoval.Removed -> {
            // As in prune: the id goes only once the board without it is saved, or the slot comes back dead
            val saved = save(removal.board)
            val id = removal.slot.appWidgetId
            if (saved || id !in savedIds) host.delete(id) else unsavedRemovals += id
            val line = Messages.widgetRemoved(number)
            WidgetStep.Done(if (saved) line else "$line; ${Messages.NOT_SAVED}")
        }
    }

    private fun afterBind(id: Int): WidgetStep = if (host.needsConfigure(id)) WidgetStep.AskConfigure(id) else commit(id)

    private fun commit(id: Int): WidgetStep {
        val entry = pending.remove(id) ?: return abandon(id, Messages.WIDGET_CANCELLED)
        val saved = save(store.board.add(WidgetSlot(id, entry.provider.component, entry.provider.heightDp, entry.provider.defaultSpan)))
        val line = Messages.widgetAdded(entry.fullName)
        return WidgetStep.Done(if (saved) line else "$line; ${Messages.NOT_SAVED}")
    }

    /** Saves a board computed outside the add flow (a moved widget); false when widgets.json could not be written. */
    fun saveBoard(board: WidgetBoard): Boolean = save(board)

    /** Saves [board]; once one is written, the removals that could not be saved before are complete. */
    private fun save(board: WidgetBoard): Boolean {
        val saved = store.save(board)
        if (saved) {
            savedIds = board.slots.map { it.appWidgetId }.toSet()
            unsavedRemovals.forEach(host::delete)
            unsavedRemovals.clear()
        }
        return saved
    }

    private fun abandon(id: Int, reason: String): WidgetStep {
        pending.remove(id)
        host.delete(id)
        return WidgetStep.Failed(reason)
    }
}
