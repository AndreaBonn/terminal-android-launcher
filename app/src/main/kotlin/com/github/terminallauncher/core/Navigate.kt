package com.github.terminallauncher.core

data class NavigationRequest(val geoUri: String, val googleUri: String) {
    /** Google Maps starts turn-by-turn on `google.navigation:`; any other maps app gets the standard `geo:` query. */
    fun uriFor(handlerPackage: String): String = if (handlerPackage == GOOGLE_MAPS) googleUri else geoUri

    companion object {
        const val GOOGLE_MAPS = "com.google.android.apps.maps"
    }
}

object Navigate {
    fun reply(place: String?, system: SystemActions): Reply {
        if (place == null) return Reply.error("uso: naviga <luogo>")
        val encoded = encodeQuery(place)
        val request = NavigationRequest("geo:0,0?q=$encoded", "google.navigation:q=$encoded")
        val opened = system.navigate(request) ?: return Reply.error("nessuna app mappe")
        return Reply.text(Messages.linkOpened(opened))
    }
}
