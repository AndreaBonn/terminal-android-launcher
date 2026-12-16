package com.github.terminallauncher.core

/**
 * The intent an alias link opens, described without Android types (A11): ACTION_VIEW on the URI, only
 * FLAG_ACTIVITY_NEW_TASK, no extras, no explicit component, so the system picks the app for the scheme.
 * `tel:` stays ACTION_VIEW and opens the dialer; ACTION_CALL is never used.
 */
data class LinkIntent(
    val action: String,
    val uri: String,
    val newTask: Boolean,
    val component: String?,
    val extras: Map<String, String>,
) {
    companion object {
        const val ACTION_VIEW = "android.intent.action.VIEW"

        fun of(link: AliasTarget.Link) =
            LinkIntent(action = ACTION_VIEW, uri = link.uri, newTask = true, component = null, extras = emptyMap())
    }
}
