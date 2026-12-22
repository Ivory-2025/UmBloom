package com.umbloom.app.ui.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InactivityTimeoutTest {
    private val start = 1_000_000L
    private val twoHours = 2 * 60 * 60 * 1000L

    @Test fun staysSignedInBeforeTwoHours() {
        assertFalse(InactivityTimeout.hasTimedOut(start, start))
        assertFalse(InactivityTimeout.hasTimedOut(start, start + twoHours - 1))
    }

    @Test fun expiresAtTwoHours() {
        assertTrue(InactivityTimeout.hasTimedOut(start, start + twoHours))
        assertTrue(InactivityTimeout.hasTimedOut(start, start + 10 * twoHours))
    }

    @Test fun noRecordedActivityIsNotExpired() {
        assertFalse(InactivityTimeout.hasTimedOut(0L, start + twoHours))
    }

    @Test fun clockMovedBackIsNotExpired() {
        assertFalse(InactivityTimeout.hasTimedOut(start, start - 1))
    }
}
