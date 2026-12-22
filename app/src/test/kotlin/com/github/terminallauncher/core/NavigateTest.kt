package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigateTest {
    private val viewed = mutableListOf<String>()
    private var accepted = true
    private var googleUri = ""
    private var handlerPackage = "org.example.maps"
    private val system = object : SystemActions by NoSystem {
        override fun navigate(request: NavigationRequest): String? {
            viewed += request.geoUri
            googleUri = request.googleUri
            return if (accepted) request.uriFor(handlerPackage) else null
        }
    }
    private val dispatcher = Dispatcher({ emptyList() }, Services(
        opener = { TerminalLine("") }, profiles = NoProfiles, system = system,
        settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
        widgets = NoWidgets.controller(), vpn = { false },
    ))
    private fun run(line: String) = dispatcher.handle(line, emptyList()).lines.map { it.text }

    @Test fun navigate_encodesSpaces() {
        run("naviga piazza duomo milano")
        assertEquals(listOf("geo:0,0?q=piazza+duomo+milano"), viewed)
    }
    @Test fun navigate_encodesComma() {
        run("naviga via Roma, 3")
        assertEquals(listOf("geo:0,0?q=via+Roma%2C+3"), viewed)
        assertEquals("google.navigation:q=via+Roma%2C+3", googleUri)
    }
    @Test fun navigate_withoutMaps_reportsError() {
        accepted = false
        assertEquals(listOf("nessuna app mappe"), run("naviga Roma"))
    }
    @Test fun uriFor_googleMaps_usesTurnByTurnUri_otherAppsGetGeo() {
        val request = NavigationRequest("geo:0,0?q=x", "google.navigation:q=x")
        assertEquals("google.navigation:q=x", request.uriFor("com.google.android.apps.maps"))
        assertEquals("geo:0,0?q=x", request.uriFor("net.osmand"))
    }
    @Test fun navigate_reportsTheUriActuallyOpened() {
        handlerPackage = "com.google.android.apps.maps"
        assertEquals(listOf(Messages.linkOpened("google.navigation:q=Roma")), run("naviga Roma"))
        handlerPackage = "net.osmand"
        assertEquals(listOf(Messages.linkOpened("geo:0,0?q=Roma")), run("naviga Roma"))
    }
    @Test fun navigate_withoutPlace_showsUsage() {
        assertEquals(listOf("uso: naviga <luogo>"), run("naviga"))
    }
}
