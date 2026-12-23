package com.zbspos.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCodeTest {
    @Test fun `same device always gets the same code`() =
        assertEquals(DeviceCode.fromSeed("9f3a"), DeviceCode.fromSeed("9f3a"))

    @Test fun `codes are unique across many devices`() {
        val codes = (1..100_000).map { DeviceCode.fromSeed("device-$it") }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.all { Regex("ZT-[0-9A-HJKMNP-TV-Z]{5}-[0-9A-HJKMNP-TV-Z]{5}").matches(it) })
    }

    @Test fun `only square application ids are accepted`() {
        assertTrue(TerminalApp.isValid("sq0idp-abcdefghijk_123"))
        assertTrue(TerminalApp.isValid("sandbox-sq0idb-abcdefghijk"))
        assertFalse(TerminalApp.isValid("EAAAabcdefghijklmnop")) // an access token
        assertFalse(TerminalApp.isValid(""))
    }
}
