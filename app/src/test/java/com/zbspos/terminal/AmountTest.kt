package com.zbspos.terminal

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountTest {
    private fun type(vararg digits: Int) = digits.fold(AmountEntry()) { a, d -> a.press(d) }

    @Test fun `digits push in from the right`() = assertEquals(1250L, type(1, 2, 5, 0).minorUnits)
    @Test fun `leading zeros are ignored`() = assertEquals(5L, type(0, 0, 5).minorUnits)
    @Test fun `double zero`() = assertEquals(1200L, type(1, 2).pressDoubleZero().minorUnits)
    @Test fun `backspace`() = assertEquals(12L, type(1, 2, 5).backspace().minorUnits)
    @Test fun `backspace on empty stays zero`() = assertTrue(AmountEntry().backspace().isZero)

    @Test fun `amount is capped`() {
        val max = AmountEntry(AmountEntry.MAX_MINOR_UNITS)
        assertEquals(max, max.press(9))
        assertEquals(max, max.pressDoubleZero())
        assertEquals(1_234_567L, AmountEntry(1_234_567L).pressDoubleZero().minorUnits)
    }

    @Test fun `formats dollars and yen`() {
        assertEquals("$1,250.05", MoneyFormat.format(125005, "USD", Locale.US))
        assertEquals("$0.00", MoneyFormat.format(0, "USD", Locale.US))
        assertEquals("¥1,250", MoneyFormat.format(1250, "JPY", Locale.US))
    }
}
