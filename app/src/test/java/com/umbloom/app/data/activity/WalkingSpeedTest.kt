package com.umbloom.app.data.activity

import org.junit.Assert.assertEquals
import org.junit.Test

class WalkingSpeedTest {
    @Test fun convertsMetersPerSecondToKilometersPerHour() {
        assertEquals(3.6, walkingSpeedKmh(100.0, 100), 0.0001)
        assertEquals(5.4, walkingSpeedKmh(150.0, 100), 0.0001)
    }

    @Test fun handlesZeroDuration() {
        assertEquals(0.0, walkingSpeedKmh(100.0, 0), 0.0001)
    }
}
