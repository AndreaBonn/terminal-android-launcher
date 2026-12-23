package com.github.terminallauncher.core

/** `widget`, `widget aggiungi [nome]`, `widget dimensione`, `widget sposta <n> <pagina>`, `widget rimuovi [n]`, `widget pulisci`. */
object WidgetCommands {
    fun reply(action: WidgetAction, widgets: WidgetController): Reply = when (action) {
        // An empty pane draws nothing: without the line, `widget` would look like it did nothing
        WidgetAction.Toggle -> Reply(
            lines = if (widgets.board.slots.isEmpty()) Reply.text(Messages.WIDGETS_EMPTY).lines else emptyList(),
            effect = UiEffect.ShowWidgetPage,
        )
        is WidgetAction.Add -> addOrSized(action, widgets)
        // T2311 gives the flow its execution: until then the command answers instead of doing nothing
        is WidgetAction.Resize -> Reply.error(Messages.WIDGET_RESIZE_PENDING)
        is WidgetAction.Move -> moveReply(action, widgets)
        is WidgetAction.Remove -> action.number?.let { replyOf(widgets.remove(it), widgets) } ?: panelMenu(widgets)
        WidgetAction.Purge -> replyOf(widgets.purgeOrphans(), widgets)
    }

    /** A size on `widget aggiungi` is for the size flow of T2310; adding at the default size would ignore the request. */
    private fun addOrSized(action: WidgetAction.Add, widgets: WidgetController): Reply {
        val name = action.name ?: return addList(widgets.catalog().entries)
        if (action.size != null) return Reply.error(Messages.widgetSizePending(name))
        return addReply(name, widgets)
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

    /** `widget aggiungi <x>`: a number picks from the list as it is now, unless an app or widget is labelled so. */
    private fun addReply(name: String, widgets: WidgetController): Reply {
        val number = name.trim().takeIf { it.all(Char::isDigit) }?.toIntOrNull()
        val catalog = widgets.catalog()
        if (number == null || catalog.entries.any { it.labelledExactly(number.toString()) }) return replyOf(widgets.add(name), widgets)
        val entry = catalog.byNumber(number)
            ?: return Reply.error(Messages.widgetNoNumber(number, catalog.entries.size)).plus(addList(catalog.entries))
        val reply = replyOf(widgets.addEntry(entry), widgets)
        return reply.copy(lines = listOf(TerminalLine(Messages.widgetAdding(entry.fullName))) + reply.lines)
    }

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

    /** `widget rimuovi` alone: the panel numbered, each row waiting in the prompt; empty, one row to add. */
    private fun panelMenu(widgets: WidgetController): Reply {
        val slots = widgets.board.slots
        if (slots.isEmpty()) {
            val add = LineAction(command = "widget ${CommandNames.WIDGET_ADD}", runsAtOnce = true, label = CommandNames.WIDGET_ADD)
            return Reply(listOf(TerminalLine(Messages.WIDGETS_NONE), TerminalLine(Messages.ADD_ROW, action = add)))
        }
        val labels = widgets.slotLabels()
        val groups = slots.withIndex().groupBy { it.value.page }.map { (page, rows) ->
            NumberedRows.Group(pageHeader(page, slots), rows.map { removeItem(it.index, labels[it.index]) })
        }
        return Reply(NumberedRows.format(groups, Messages.WIDGETS_REMOVE_GUIDE))
    }

    /** The header of a page of the list; a panel of one page has none, as before pages existed. */
    private fun pageHeader(page: Int, slots: List<WidgetSlot>): String? =
        if (slots.all { it.page == slots.first().page }) null else Messages.widgetPageHeader(page + 1)

    private fun removeItem(index: Int, label: String): NumberedRows.Item {
        val command = "widget ${CommandNames.WIDGET_REMOVE} ${index + 1} "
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
