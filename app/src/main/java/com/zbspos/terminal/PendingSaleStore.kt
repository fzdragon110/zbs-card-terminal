package com.zbspos.terminal

import android.content.Context

/**
 * Remembers the sale in flight. If the phone dies or Android kills the app mid-payment, the next
 * launch warns the cashier to check Square before charging the customer a second time.
 * No card data is ever stored.
 */
class PendingSaleStore(context: Context) {

    data class PendingSale(val reference: String, val minorUnits: Long, val currency: String)

    private val prefs = context.applicationContext
        .getSharedPreferences("pending_sale", Context.MODE_PRIVATE)

    // commit(), not apply(): this must be on disk before the card can be charged.
    fun save(sale: PendingSale): Boolean = prefs.edit()
        .putString("reference", sale.reference)
        .putLong("amount", sale.minorUnits)
        .putString("currency", sale.currency)
        .commit()

    fun load(): PendingSale? {
        val reference = prefs.getString("reference", null) ?: return null
        val currency = prefs.getString("currency", null) ?: return null
        return PendingSale(reference, prefs.getLong("amount", 0), currency)
    }

    fun clear() {
        prefs.edit().clear().commit()
    }
}
