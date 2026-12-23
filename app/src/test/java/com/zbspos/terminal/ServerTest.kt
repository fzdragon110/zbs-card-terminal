package com.zbspos.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ServerTest {
    private val active = """{"status":"active","checkNumber":"123 456","applicationId":"sq0idp-abcdefghijk",
        "merchantName":"Golden Wok","locationName":"Main","locationId":"L1","tokenId":"t1","accessToken":"secret"}"""

    @Test fun `active reply carries the grant`() {
        val reply = ServerReply.parse(active)
        assertEquals(ServerReply.Status.ACTIVE, reply.status)
        assertEquals("L1", reply.grant?.locationId)
    }

    @Test fun `every other status carries no grant`() {
        for ((name, status) in mapOf(
            "pending" to ServerReply.Status.WAITING,
            "disabled" to ServerReply.Status.DISABLED,
            "merchant_unavailable" to ServerReply.Status.MERCHANT_UNAVAILABLE,
        )) {
            val reply = ServerReply.parse(active.replace("\"active\"", "\"$name\""))
            assertEquals(status, reply.status)
            assertNull(reply.grant)
        }
    }

    @Test fun `anything unexpected is rejected, never treated as active`() {
        for (text in listOf("<html>Wi-Fi sign-in</html>", "{}", """{"status":"retry","checkNumber":"1"}""",
            """{"status":"active","checkNumber":"123 456"}""")) {
            assertThrows(Exception::class.java) { ServerReply.parse(text) }
        }
    }

    @Test fun `server address is cleaned up and must be secure`() {
        assertEquals("https://terminal.example.com", ServerAddress.normalize(" Terminal.Example.com "))
        assertEquals("https://terminal.example.com", ServerAddress.normalize("https://terminal.example.com/connect?x=1"))
        for (bad in listOf("http://terminal.example.com", "", "terminal", "https://user@evil.com", "a b.com")) {
            assertNull(bad, ServerAddress.normalize(bad))
        }
    }
}
