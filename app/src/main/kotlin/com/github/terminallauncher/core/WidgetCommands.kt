package com.github.terminallauncher.core

/** `widget`, `widget aggiungi [nome]`, `widget rimuovi <n>`, `widget pulisci`. */
object WidgetCommands {
    fun reply(action: WidgetAction, widgets: WidgetController): Reply = when (action) {
        // An empty pane draws nothing: without the line, `widget` would look like it did nothing
        WidgetAction.Toggle -> Reply(
            lines = if (widgets.board.slots.isEmpty()) Reply.text(Messages.WIDGETS_EMPTY).lines else emptyList(),
            effect = UiEffect.ShowWidgetPage,
        )
        is WidgetAction.Add -> action.name?.let { replyOf(widgets.add(it), widgets) }
            ?: Reply.text(Messages.widgetChoices(widgets.providerLabels()))
        is WidgetAction.Remove -> replyOf(widgets.remove(action.number), widgets)
        WidgetAction.Purge -> replyOf(widgets.purgeOrphans(), widgets)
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
