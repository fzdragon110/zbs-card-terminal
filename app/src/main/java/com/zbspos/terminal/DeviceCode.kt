package com.zbspos.terminal

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.util.UUID

/**
 * A unique code for this hardware, such as "ZT-7K3FQ-9M2XA". It is derived from Android's
 * per-device ID, so it survives app updates and reinstalls. A factory reset, or signing the app
 * with a different key, produces a new code.
 */
object DeviceCode {
    // No I, L, O or U, so a code can be read over the phone without mix-ups.
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    @SuppressLint("HardwareIds")
    fun get(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ANDROID_ID
        )
        return fromSeed(if (androidId.isNullOrBlank()) fallbackId(context) else androidId)
    }

    fun fromSeed(seed: String): String {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest("zbs-terminal:$seed".toByteArray(Charsets.UTF_8))
        val code = String(CharArray(10) { ALPHABET[hash[it].toInt() and 31] })
        return "ZT-${code.take(5)}-${code.drop(5)}"
    }

    private fun fallbackId(context: Context): String {
        val prefs = context.getSharedPreferences("device", Context.MODE_PRIVATE)
        return prefs.getString("id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("id", it).commit()
        }
    }
}
