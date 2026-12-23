package com.umbloom.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class UserMessageTest {
    @Test
    fun `keeps the reason and drops the request details`() {
        val error = Exception("Mission has expired\nURL: https://example.com\nHeaders: [Authorization=[Bearer abc]]")
        assertEquals("Mission has expired", error.userMessage("Fallback"))
    }

    @Test
    fun `uses the fallback when the first line has an address`() {
        assertEquals("Fallback", Exception("HTTP request to https://example.com failed").userMessage("Fallback"))
    }

    @Test
    fun `uses the fallback when there is no message`() {
        assertEquals("Fallback", Exception().userMessage("Fallback"))
        assertEquals("Fallback", null.userMessage("Fallback"))
    }
}
