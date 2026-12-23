package com.zbspos.terminal

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object MoneyFormat {
    /** Formats smallest-unit amounts: 1250 USD is $12.50, 1250 JPY is ¥1,250. */
    fun format(minorUnits: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val currency = Currency.getInstance(currencyCode)
        val digits = currency.defaultFractionDigits
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.currency = currency
        formatter.minimumFractionDigits = digits
        formatter.maximumFractionDigits = digits
        return formatter.format(BigDecimal.valueOf(minorUnits, digits))
    }
}
