package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AliasBookTest {
    private fun add(name: String, destination: String) = AliasBook().add(name, destination)

    private fun target(name: String, destination: String): AliasTarget =
        (add(name, destination) as AliasResult.Added).book.entries.getValue(name)

    private fun reason(name: String, destination: String): AliasRejection =
        (add(name, destination) as AliasResult.Rejected).reason

    @Test
    fun appAlias_isValid() {
        assertEquals(AliasTarget.App("whatsapp"), target("wa", "whatsapp"))
    }

    @Test
    fun badNames_areRejected() {
        assertEquals(AliasRejection.INVALID_NAME, reason("w a", "whatsapp"))
        assertEquals(AliasRejection.INVALID_NAME, reason("x".repeat(21), "whatsapp"))
        assertEquals(AliasRejection.COMMAND_NAME, reason("aiuto", "x"))
        assertEquals(AliasRejection.COMMAND_NAME, reason("alias", "x"))
    }

    @Test
    fun links_withAnySafeScheme_areLinks() {
        listOf(
            "https://www.ilmeteo.it", "ssh://bonn@nas.local", "vnc://10.0.0.5", "rdp://pc.local",
            "sftp://nas.local/foto", "tel:+390701234567", "geo:0,0?q=Roma", "mailto:a@b.it",
        ).forEach { assertEquals(it, AliasTarget.Link(it), target("x", it)) }
    }

    @Test
    fun dangerousSchemes_areRejectedWithTheirReason() {
        assertEquals(AliasRejection.SCRIPT_SCHEME, reason("x", "javascript:alert(1)"))
        assertEquals(AliasRejection.LOCAL_DATA_SCHEME, reason("x", "file:///sdcard/x"))
        assertEquals(AliasRejection.LOCAL_DATA_SCHEME, reason("x", "content://x/y"))
        assertEquals(AliasRejection.INTENT_SCHEME, reason("x", "intent:#Intent;end"))
        assertEquals(AliasRejection.SCRIPT_SCHEME, reason("x", "JavaScript:alert(1)"))
    }

    @Test
    fun passwordInUri_isRejected() {
        assertEquals(AliasRejection.PASSWORD_IN_URI, reason("x", "ssh://u:segreto@host"))
    }

    @Test
    fun remove_dropsTheAlias() {
        val book = (add("wa", "whatsapp") as AliasResult.Added).book
        assertTrue(book.remove("wa").entries.isEmpty())
    }

    @Test
    fun codec_roundTrip_isLossless() {
        var book = AliasBook()
        listOf("wa" to "whatsapp", "nas" to "ssh://bonn@nas.local", "meteo" to "https://www.ilmeteo.it").forEach {
            book = (book.add(it.first, it.second) as AliasResult.Added).book
        }
        assertEquals(book, AliasCodec.decode(AliasCodec.encode(book)))
    }

    @Test
    fun passwordWithoutDoubleSlash_isRejected() {
        assertEquals(AliasRejection.PASSWORD_IN_URI, reason("x", "https:admin:segreto@nas.local"))
        assertEquals(AliasRejection.PASSWORD_IN_URI, reason("x", "https:\\\\admin:segreto@nas.local"))
        assertEquals(AliasRejection.PASSWORD_IN_URI, reason("x", "https:/\\admin:segreto@nas.local"))
    }

    @Test
    fun colonAndAtInFragment_areNotAPassword() {
        assertEquals(AliasTarget.Link("https://example.com#a:b@x"), target("x", "https://example.com#a:b@x"))
    }

    @Test
    fun destinationWithSpaces_isAnAppName() {
        assertEquals(AliasTarget.App("Notes: work"), target("w", "Notes: work"))
    }

    @Test
    fun overlongDestination_isRejected() {
        assertEquals(AliasRejection.TOO_LONG, reason("x", "https://e.org/" + "a".repeat(AliasBook.MAX_DESTINATION)))
    }

    @Test
    fun decode_handWrittenRefusedLink_isDropped() {
        val text = """{"aliases":[{"name":"ok","type":"link","target":"https://e.org"},""" +
            """{"name":"bad","type":"link","target":"javascript:alert(1)"}]}"""
        assertEquals(setOf("ok"), AliasCodec.decode(text).entries.keys)
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_nullTarget_isACorruptFile() {
        AliasCodec.decode("""{"aliases":[{"name":"x","type":"app","target":null}]}""")
    }

    @Test
    fun backslashBeforeTheRealUserInfo_isStillAPassword() {
        // android.net.Uri ends the authority only at / ? #, so it reads userinfo "x\\@u:pw"
        assertEquals(AliasRejection.PASSWORD_IN_URI, reason("x", "https://x\\@u:pw@host"))
    }
}
