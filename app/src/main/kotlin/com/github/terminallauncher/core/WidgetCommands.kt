package com.github.terminallauncher.core

/** `widget`, `widget aggiungi [nome]`, `widget rimuovi [n]`, `widget pulisci`. */
object WidgetCommands {
    fun reply(action: WidgetAction, widgets: WidgetController): Reply = when (action) {
        // An empty pane draws nothing: without the line, `widget` would look like it did nothing
        WidgetAction.Toggle -> Reply(
            lines = if (widgets.board.slots.isEmpty()) Reply.text(Messages.WIDGETS_EMPTY).lines else emptyList(),
            effect = UiEffect.ShowWidgetPage,
        )
        is WidgetAction.Add -> action.name?.let { replyOf(widgets.add(it), widgets) }
            ?: Reply.text(Messages.widgetChoices(widgets.providerLabels()))
        is WidgetAction.Remove -> action.number?.let { replyOf(widgets.remove(it), widgets) } ?: panelMenu(widgets)
        WidgetAction.Purge -> replyOf(widgets.purgeOrphans(), widgets)
    }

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
        is WidgetStep.Failed -> Reply.error(step.line)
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
