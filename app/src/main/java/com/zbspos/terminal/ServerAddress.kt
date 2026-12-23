package com.zbspos.terminal

import java.net.URI

object ServerAddress {
    /** Accepts "terminal.example.com" or a pasted link; returns "https://host", or null if unusable. */
    fun normalize(input: String): String? {
        val text = input.trim()
        if (text.startsWith("http://", ignoreCase = true)) return null
        val withScheme = if (text.startsWith("https://", ignoreCase = true)) text else "https://$text"
        val uri = try { URI(withScheme) } catch (_: Exception) { return null }
        val host = uri.host?.lowercase() ?: return null
        if (!host.contains('.') || uri.userInfo != null) return null
        return if (uri.port == -1) "https://$host" else "https://$host:${uri.port}"
    }
}
