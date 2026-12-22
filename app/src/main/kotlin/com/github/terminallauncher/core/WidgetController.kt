package com.github.terminallauncher.core

/**
 * An installed widget provider: label to type, flattened component, default height, the label of the app that
 * ships it and its default size in launcher grid cells ("4x2").
 */
data class WidgetProvider(
    val label: String,
    val component: String,
    val heightDp: Int,
    val appLabel: String = "",
    val cells: String = "",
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
    data class Failed(val line: String) : WidgetStep
    data class AskBind(val appWidgetId: Int, val provider: String) : WidgetStep
    data class AskConfigure(val appWidgetId: Int) : WidgetStep
}

/**
 * `widget aggiungi` as a small state machine: allocate an id, bind it (asking the user if needed), configure it
 * if the provider wants, then add it to the board. Any refusal or cancel deletes the id, so none is leaked.
 */
class WidgetController(private val host: WidgetHost, private val store: WidgetStore) {
    private val pending = mutableMapOf<Int, WidgetProvider>()
    private var reportedOrphans = emptySet<Int>()

    // Ids of removed slots whose board could not be saved: widgets.json still uses them, so they are no orphans
    private val unsavedRemovals = mutableSetOf<Int>()

    // Ids of the board last written to widgets.json (the board is loaded from it when this controller is built)
    private var savedIds = store.board.slots.map { it.appWidgetId }.toSet()

    fun providerLabels(): List<String> = labelled(host.providers()).map { it.label }.sorted()

    /**
     * What each panel row calls its widget, in board order: the catalog name with its app ("Meteo (Google)", with
     * the size when the app has two of that name), never a class name. Providers are read once for the whole list.
     */
    fun slotLabels(): List<String> {
        val names = WidgetCatalog(host.providers()).entries.associate { it.provider.component to it.fullName }
        return board.slots.map { names[it.provider] ?: Messages.widgetUninstalled(it.provider.substringBefore('/')) }
    }

    /** Providers sharing a label (two "Orologio") get their component appended, so each can be typed. */
    private fun labelled(providers: List<WidgetProvider>): List<WidgetProvider> {
        val duplicated = providers.groupingBy { it.label.lowercase() }.eachCount().filterValues { it > 1 }.keys
        return providers.map { if (it.label.lowercase() in duplicated) it.copy(label = "${it.label} (${it.component})") else it }
    }

    val board: WidgetBoard
        get() = store.board

    fun add(name: String): WidgetStep {
        val providers = labelled(host.providers())
        val asApps = providers.map { AppEntry(it.label, it.component, it.component, 0) }
        val matches = AppMatcher.match(name, asApps)
        val chosen = (matches.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: matches.singleOrNull())
            ?: return WidgetStep.Failed(Messages.widgetNotFound(name) + " " + Messages.widgetChoices(providers.map { it.label }))
        val provider = providers[asApps.indexOf(chosen.entry)]
        val id = host.allocate()
        pending[id] = provider
        return if (host.bindIfAllowed(id, provider.component)) afterBind(id) else WidgetStep.AskBind(id, provider.component)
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
        val provider = pending.remove(id) ?: return abandon(id, Messages.WIDGET_CANCELLED)
        val saved = save(store.board.add(WidgetSlot(id, provider.component, provider.heightDp)))
        val line = Messages.widgetAdded(provider.label)
        return WidgetStep.Done(if (saved) line else "$line; ${Messages.NOT_SAVED}")
    }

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
