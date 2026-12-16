package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnCommandTest {
    private val tailscale = AppEntry("Tailscale", VpnCommands.TAILSCALE_PACKAGE, "com.tailscale.ipn.MainActivity", 0)
    private val nord = AppEntry("NordVPN", VpnCommands.NORD_PACKAGE, "com.nordvpn.android.Main", 0)

    private class FakeVpn(var accepts: Boolean = true) : VpnControl {
        val sent = mutableListOf<VpnIntent>()
        override fun send(intent: VpnIntent) = accepts.also { sent += intent }
    }

    private val vpn = FakeVpn()
    private val opened = mutableListOf<AppEntry>()

    private fun run(line: String, apps: List<AppEntry> = listOf(tailscale, nord)) =
        VpnCommands.reply(CommandParser.parse(line) as Command.Vpn, apps, { opened += it; TerminalLine("→ ${it.label}") }, vpn)
            .lines.map { it.text }

    @Test
    fun vpnSu_sendsConnectToTailscale() {
        assertEquals(listOf("richiesta inviata a Tailscale (controlla l'icona della chiave nella barra)"), run("vpn su"))
        assertEquals(listOf(VpnIntent("com.tailscale.ipn.CONNECT_VPN", "com.tailscale.ipn")), vpn.sent)
    }

    @Test
    fun vpnGiu_sendsDisconnect() {
        run("vpn giu")
        assertEquals("com.tailscale.ipn.DISCONNECT_VPN", vpn.sent.single().action)
    }

    @Test
    fun tailscaleMissing_saysSoAndSendsNothing() {
        assertEquals(listOf(Messages.appMissing("Tailscale")), run("vpn su", apps = listOf(nord)))
        assertTrue(vpn.sent.isEmpty())
    }

    @Test
    fun refusedRequest_opensTheApp() {
        vpn.accepts = false
        assertEquals(listOf(Messages.VPN_REQUEST_FAILED, "→ Tailscale"), run("vpn su"))
        assertEquals(listOf(tailscale), opened)
    }

    @Test
    fun vpnAlone_opensTailscale_andNordOpensNordVpn() {
        run("vpn")
        run("vpn nord")
        assertEquals(listOf(tailscale, nord), opened)
        assertTrue(vpn.sent.isEmpty())
    }

    @Test
    fun unknownVpnWord_isUnknown() {
        assertEquals(Command.Unknown("vpn forse"), CommandParser.parse("vpn forse"))
    }

    @Test
    fun vpnSu_tailscaleOnlyInWorkProfile_isMissingAndSendsNothing() {
        val workTailscale = tailscale.copy(userSerial = 10, profile = ProfileKind.WORK)
        assertEquals(listOf("Tailscale non è installata"), run("vpn su", listOf(workTailscale, nord)))
        assertTrue(vpn.sent.isEmpty())
    }

    @Test
    fun vpn_tailscaleOnlyAsAppInfoEntry_isMissing() {
        val infoEntry = tailscale.copy(isSynthetic = true)
        assertEquals(listOf("Tailscale non è installata"), run("vpn", listOf(infoEntry, nord)))
        assertTrue(opened.isEmpty())
    }
    @Test
    fun vpn_missingTailscale_reportsMissing() {
        assertEquals(listOf("Tailscale non è installata"), run("vpn", listOf(nord)))
    }

    @Test
    fun vpnNord_missingNordVpn_reportsMissing() {
        assertEquals(listOf("NordVPN non è installata"), run("vpn nord", listOf(tailscale)))
    }

    @Test
    fun vpnGiu_missingTailscale_reportsMissing() {
        assertEquals(listOf("Tailscale non è installata"), run("vpn giu", listOf(nord)))
    }

}
