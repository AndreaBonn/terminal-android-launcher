package com.github.terminallauncher.core

/** `widget`, `widget aggiungi [nome] [LxA]`, `widget dimensione [n [LxA]]`, `widget sposta <n> <pagina>`, `widget rimuovi [n]`, `widget pulisci`, `widget stato`. */
object WidgetCommands {
    fun reply(action: WidgetAction, widgets: WidgetController): Reply = when (action) {
        // An empty pane draws nothing: without the line, `widget` would look like it did nothing
        WidgetAction.Toggle -> Reply(
            lines = if (widgets.board.slots.isEmpty()) Reply.text(Messages.WIDGETS_EMPTY).lines else emptyList(),
            effect = UiEffect.ShowWidgetPage,
        )
        is WidgetAction.Add -> action.name?.let { addReply(it, action.size, widgets) } ?: addList(widgets.catalog().entries)
        is WidgetAction.Resize -> resizeReply(action, widgets)
        is WidgetAction.Move -> moveReply(action, widgets)
        is WidgetAction.Remove -> action.number?.let { replyOf(widgets.remove(it), widgets) }
            ?: panelMenu(widgets, CommandNames.WIDGET_REMOVE, Messages.WIDGETS_REMOVE_GUIDE)
        WidgetAction.Purge -> replyOf(widgets.purgeOrphans(), widgets)
        WidgetAction.Status -> Reply.text(widgets.statusLine())
    }

    /** `widget sposta <n> <pagina>`: every reply names the widget, as the numbers of the others shift. */
    private fun moveReply(action: WidgetAction.Move, widgets: WidgetController): Reply {
        val move = widgets.board.move(action.number, action.page)
        val label = widgets.slotLabels().getOrNull(action.number - 1) ?: action.number.toString()
        val saved = move !is WidgetMove.Moved || widgets.saveBoard(move.board)
        return moveOutcome(move, label, saved)
    }

    /** The reply to a [move] of the widget called [label]; [saved] false adds the warning of an unwritable file. */
    internal fun moveOutcome(move: WidgetMove, label: String, saved: Boolean = true): Reply = when (move) {
        is WidgetMove.OutOfRange -> Reply.error(Messages.widgetOutOfRange(move.number, move.count))
        is WidgetMove.NoPage -> Reply.error("$label: ${Messages.widgetPageMissing(move.page, move.last)}")
        is WidgetMove.Full -> Reply.error("$label: ${Messages.widgetPageFull(move.page, "${move.slot.span.w}x${move.slot.span.h}")}")
        is WidgetMove.AlreadyThere -> Reply.text(Messages.widgetAlreadyOnPage(label, move.page))
        is WidgetMove.Moved -> Reply.text(Messages.widgetMoved(label, move.page) + if (saved) "" else "; ${Messages.NOT_SAVED}")
    }

    /** `widget aggiungi <x> [LxA]`: a number picks from the list as it is now, unless an app or widget is labelled so. */
    private fun addReply(name: String, size: CellSpan?, widgets: WidgetController): Reply {
        val number = name.trim().takeIf { it.all(Char::isDigit) }?.toIntOrNull()
        val catalog = widgets.catalog()
        if (number == null || catalog.entries.any { it.labelledExactly(number.toString()) }) {
            return when (val found = widgets.resolve(name)) {
                is EntryLookup.Found -> addSized(found.entry, size, widgets, announce = false)
                is EntryLookup.Missing -> replyOf(found.failure, widgets)
            }
        }
        val entry = catalog.byNumber(number)
            ?: return Reply.error(Messages.widgetNoNumber(number, catalog.entries.size)).plus(addList(catalog.entries))
        return addSized(entry, size, widgets, announce = true)
    }

    /**
     * Starts the add of [entry] at [size], or at its default when the provider allows no other; with a choice to make
     * (no size typed, several allowed) or a size it does not allow, the sizes are listed and no id is allocated (I13).
     */
    private fun addSized(entry: CatalogEntry, size: CellSpan?, widgets: WidgetController, announce: Boolean): Reply {
        val sizes = entry.provider.allowedSizes()
        val list = { sizeList(entry.fullName, sizes, "widget ${CommandNames.WIDGET_ADD} ${entry.number}", atOnce = true) }
        if (size != null && size !in sizes) return Reply.error(Messages.widgetSizeNotAllowed(size.label(), entry.fullName)).plus(list())
        if (size == null && sizes.size > 1) return list()
        val reply = replyOf(widgets.addEntry(entry, size ?: entry.provider.defaultSpan), widgets)
        return if (announce) reply.copy(lines = listOf(TerminalLine(Messages.widgetAdding(entry.fullName))) + reply.lines) else reply
    }

    /** The sizes of a widget as numbered rows under a title; the first is the provider's default. */
    private fun sizeList(label: String, sizes: List<CellSpan>, commandPrefix: String, atOnce: Boolean): Reply {
        val items = sizes.mapIndexed { index, span ->
            val command = "$commandPrefix ${span.label()}"
            val action = LineAction(command = command, runsAtOnce = atOnce && TapRun.runsAtOnce(command), label = span.label())
            NumberedRows.Item(span.label() + if (index == 0) Messages.WIDGET_SIZE_DEFAULT else "", action)
        }
        return Reply(NumberedRows.format(listOf(NumberedRows.Group(null, items)), Messages.widgetSizeTitle(label)))
    }

    private fun CellSpan.label() = "${w}x$h"

    /** `widget dimensione [n [LxA]]`: the panel to pick from, the sizes of one widget, or the change itself. */
    private fun resizeReply(action: WidgetAction.Resize, widgets: WidgetController): Reply {
        val number = action.number
            ?: return if (widgets.board.slots.isEmpty()) Reply.error(Messages.WIDGETS_NONE)
            else panelMenu(widgets, CommandNames.WIDGET_RESIZE, Messages.WIDGETS_RESIZE_GUIDE)
        val sizes = widgets.sizesOf(number) ?: return Reply.error(noWidgetNumber(number, widgets.board.slots.size))
        val label = widgets.slotLabels()[number - 1]
        val list = { sizeList(label, sizes, "widget ${CommandNames.WIDGET_RESIZE} $number", atOnce = false) }
        val size = action.size ?: return list()
        if (size !in sizes) return Reply.error(Messages.widgetSizeNotAllowed(size.label(), label)).plus(list())
        return when (val resize = widgets.board.resize(number, size)) {
            is WidgetResize.OutOfRange -> Reply.error(noWidgetNumber(resize.number, resize.count))
            is WidgetResize.Resized -> {
                val saved = widgets.saveBoard(resize.board)
                val line = if (resize.moved) Messages.widgetResizedToPage(label, size.label(), resize.page) else Messages.widgetResized(label, size.label())
                Reply.text(if (saved) line else "$line; ${Messages.NOT_SAVED}")
            }
        }
    }

    private fun noWidgetNumber(number: Int, count: Int) =
        if (count == 0) Messages.WIDGETS_NONE else Messages.widgetNoNumber(number, count)

    /** The widget list: one header per app, numbered rows that add on tap, a guide on top. */
    private fun addList(entries: List<CatalogEntry>): Reply {
        if (entries.isEmpty()) return Reply.text(Messages.WIDGETS_NONE_INSTALLED)
        val groups = entries.groupBy { it.provider.appLabel }.map { (app, items) ->
            NumberedRows.Group(app.ifBlank { null }, items.map(::addItem))
        }
        return Reply(NumberedRows.format(groups, Messages.WIDGETS_ADD_GUIDE))
    }

    private fun addItem(entry: CatalogEntry): NumberedRows.Item {
        val command = "widget ${CommandNames.WIDGET_ADD} ${entry.number}"
        val action = LineAction(command = command, runsAtOnce = TapRun.runsAtOnce(command), label = entry.fullName)
        return NumberedRows.Item(entry.name, action, entry.number)
    }

    private fun Reply.plus(other: Reply) = copy(lines = lines + other.lines)

    private fun CatalogEntry.labelledExactly(text: String) =
        AppNames.normalize(provider.label) == text || AppNames.normalize(provider.appLabel) == text

    /** `widget rimuovi` or `dimensione` alone: the panel numbered, each row waiting in the prompt; empty, one row to add. */
    private fun panelMenu(widgets: WidgetController, verb: String, guide: String): Reply {
        val slots = widgets.board.slots
        if (slots.isEmpty()) {
            val add = LineAction(command = "widget ${CommandNames.WIDGET_ADD}", runsAtOnce = true, label = CommandNames.WIDGET_ADD)
            return Reply(listOf(TerminalLine(Messages.WIDGETS_NONE), TerminalLine(Messages.ADD_ROW, action = add)))
        }
        val labels = widgets.slotLabels()
        val groups = slots.withIndex().groupBy { it.value.page }.map { (page, rows) ->
            NumberedRows.Group(pageHeader(page, slots), rows.map { panelItem(verb, it.index, labels[it.index]) })
        }
        return Reply(NumberedRows.format(groups, guide))
    }

    /** The header of a page of the list; a panel of one page has none, as before pages existed. */
    private fun pageHeader(page: Int, slots: List<WidgetSlot>): String? =
        if (slots.all { it.page == slots.first().page }) null else Messages.widgetPageHeader(page + 1)

    private fun panelItem(verb: String, index: Int, label: String): NumberedRows.Item {
        val command = "widget $verb ${index + 1} "
        return NumberedRows.Item(label, LineAction(command = command, runsAtOnce = false, label = label), number = index + 1)
    }

    private fun replyOf(step: WidgetStep, widgets: WidgetController): Reply = when (step) {
        is WidgetStep.Done -> Reply.text(step.line)
        is WidgetStep.Failed -> Reply.error(step.line).plus(
            if (step.choices.isEmpty()) Reply() else addList(step.choices),
        )
        is WidgetStep.AskBind -> Reply(
            effect = UiEffect.SystemRequest(SystemScreen.WidgetBind(step.appWidgetId, step.provider)) { granted ->
                replyOf(widgets.onBindResult(step.appWidgetId, granted), widgets)
            },
        )
        is WidgetStep.AskConfigure -> Reply(
            effect = UiEffect.SystemRequest(SystemScreen.WidgetConfigure(step.appWidgetId)) { done ->
                replyOf(widgets.onConfigureResult(step.appWidgetId, done), widgets)
            },
        )
    }
}
