package com.umbloom.app.ui.mission

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountTextTest {
    @Test
    fun keepsDecimalsOnlyWhenNeeded() {
        assertEquals("0.8", amountText(0.8))
        assertEquals("1.1", amountText(1.13))
        assertEquals("5", amountText(5.0))
        assertEquals("3000", amountText(3000.0))
    }
}
