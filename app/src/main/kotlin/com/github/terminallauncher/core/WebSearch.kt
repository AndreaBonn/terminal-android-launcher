package com.github.terminallauncher.core

import java.net.URLEncoder

object WebSearch {
    fun reply(query: String?, system: SystemActions): Reply {
        if (query == null) return Reply.error("uso: cerca <testo>")
        val url = "https://www.google.com/search?q=${encodeQuery(query)}"
        return if (system.view(LinkIntent.of(AliasTarget.Link(url)))) {
            Reply.text(Messages.linkOpened(url))
        } else {
            Reply.error("nessun browser per la ricerca")
        }
    }
}

internal fun encodeQuery(query: String): String = URLEncoder.encode(query, "UTF-8")
