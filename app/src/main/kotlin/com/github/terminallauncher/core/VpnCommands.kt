package com.github.terminallauncher.core

enum class VpnAction { OPEN, UP, DOWN, NORD }

/** The VPN app's automation action, limited to its package (docs/adr/004-vpn.md). */
data class VpnIntent(val action: String, val packageName: String)

/** Starts a VpnIntent (platform/SystemIntents); false when the activity is missing or protected. */
fun interface VpnControl {
    fun send(intent: VpnIntent): Boolean
}

/**
 * `vpn` opens Tailscale, `vpn su` / `vpn giu` ask Tailscale to connect or disconnect through its exported
 * AutomationActivity, `vpn nord` opens NordVPN. Tailscale reports no result, so the terminal says the request
 * was sent, not that the VPN is on.
 */
object VpnCommands {
    const val TAILSCALE_PACKAGE = "com.tailscale.ipn"
    const val NORD_PACKAGE = "com.nordvpn.android"
    private const val CONNECT = "com.tailscale.ipn.CONNECT_VPN"
    private const val DISCONNECT = "com.tailscale.ipn.DISCONNECT_VPN"
    private const val TAILSCALE = "Tailscale"
    private const val NORDVPN = "NordVPN"

    fun reply(command: Command.Vpn, apps: List<AppEntry>, opener: AppOpener, vpn: VpnControl): Reply {
        val tailscale = mainApp(apps, TAILSCALE_PACKAGE)
        return when (command.action) {
            VpnAction.OPEN -> tailscale?.let { Reply(listOf(opener.open(it))) } ?: Reply.error(Messages.appMissing(TAILSCALE))
            VpnAction.NORD -> mainApp(apps, NORD_PACKAGE)?.let { Reply(listOf(opener.open(it))) }
                ?: Reply.error(Messages.appMissing(NORDVPN))
            VpnAction.UP -> request(CONNECT, tailscale, opener, vpn)
            VpnAction.DOWN -> request(DISCONNECT, tailscale, opener, vpn)
        }
    }

    private fun request(action: String, tailscale: AppEntry?, opener: AppOpener, vpn: VpnControl): Reply {
        tailscale ?: return Reply.error(Messages.appMissing(TAILSCALE))
        if (vpn.send(VpnIntent(action, TAILSCALE_PACKAGE))) return Reply.text(Messages.VPN_REQUEST_SENT)
        return Reply(listOf(TerminalLine(Messages.VPN_REQUEST_FAILED, LineKind.ERROR), opener.open(tailscale)))
    }

    private fun mainApp(apps: List<AppEntry>, packageName: String): AppEntry? =
        apps.firstOrNull { it.packageName == packageName && it.profile == ProfileKind.MAIN && !it.isSynthetic }
}
