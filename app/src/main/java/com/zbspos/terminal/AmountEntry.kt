package com.zbspos.terminal

/**
 * Card-terminal style amount entry: digits push in from the right, so 1-2-5-0 is 12.50.
 * Kept in the smallest currency unit (cents) as a Long; never use floating point for money.
 */
data class AmountEntry(val minorUnits: Long = 0) {

    val isZero: Boolean get() = minorUnits == 0L

    fun press(digit: Int): AmountEntry {
        require(digit in 0..9)
        val next = minorUnits * 10 + digit
        return if (next > MAX_MINOR_UNITS) this else AmountEntry(next)
    }

    /** "00" is all-or-nothing, so it never adds only one of the two zeros. */
    fun pressDoubleZero(): AmountEntry {
        val next = minorUnits * 100
        return if (next > MAX_MINOR_UNITS) this else AmountEntry(next)
    }

    fun backspace(): AmountEntry = AmountEntry(minorUnits / 10)

    companion object {
        /** 999,999.99 */
        const val MAX_MINOR_UNITS = 99_999_999L
    }
}
