package com.github.terminallauncher.core

/** `widget`, `widget aggiungi [nome]`, `widget rimuovi [n]`, `widget pulisci`. */
object WidgetCommands {
    fun reply(action: WidgetAction, widgets: WidgetController): Reply = when (action) {
        // An empty pane draws nothing: without the line, `widget` would look like it did nothing
        WidgetAction.Toggle -> Reply(
            lines = if (widgets.board.slots.isEmpty()) Reply.text(Messages.WIDGETS_EMPTY).lines else emptyList(),
            effect = UiEffect.ShowWidgetPage,
        )
        is WidgetAction.Add -> action.name?.let { addReply(it, widgets) } ?: addList(widgets.catalog().entries)
        is WidgetAction.Remove -> action.number?.let { replyOf(widgets.remove(it), widgets) } ?: panelMenu(widgets)
        WidgetAction.Purge -> replyOf(widgets.purgeOrphans(), widgets)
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
        val items = widgets.slotLabels().mapIndexed { index, label ->
            val command = "widget ${CommandNames.WIDGET_REMOVE} ${index + 1} "
            NumberedRows.Item(label, LineAction(command = command, runsAtOnce = false, label = label))
        }
        return Reply(NumberedRows.format(listOf(NumberedRows.Group(null, items)), Messages.WIDGETS_REMOVE_GUIDE))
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
