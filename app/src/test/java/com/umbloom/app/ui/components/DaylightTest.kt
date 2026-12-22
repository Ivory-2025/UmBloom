package com.umbloom.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class DaylightTest {
    private fun at(time: String) = Daylight.at(LocalTime.parse(time))

    @Test
    fun skyFollowsTheClock() {
        assertEquals(Daylight.NIGHT, at("00:00"))
        assertEquals(Daylight.NIGHT, at("06:29"))
        assertEquals(Daylight.MORNING, at("06:30"))
        assertEquals(Daylight.AFTERNOON, at("11:00"))
        assertEquals(Daylight.SUNSET, at("17:30"))
        assertEquals(Daylight.NIGHT, at("19:30"))
    }
}
