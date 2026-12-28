package com.umbloom.app.domain

import com.umbloom.app.data.Place
import com.umbloom.app.data.location.LocationSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShuttleCheckInTest {
    private val fsktmStop = Place("BUS_FSKTM", "Bus stop - FSKTM", "bus_stop", 3.128362846, 101.6501587)
    private val kk5Stop = Place("BUS_KK5", "Bus stop - KK5", "bus_stop", 3.126774499, 101.6597584)
    private val faculty = Place("FSKTM", "FSKTM", "faculty", 3.1283, 101.6501)
    private val places = listOf(faculty, kk5Stop, fsktmStop)

    @Test
    fun picksTheClosestBusStopAndIgnoresOtherPlaces() {
        val nearest = nearestStop(places, faculty.lat, faculty.lng)!!
        assertEquals("BUS_FSKTM", nearest.stop.code)
        assertTrue(nearest.inRange)
    }

    @Test
    fun onlyWithin150MetresIsInRange() {
        // 0.001 degrees of latitude is about 111 m
        assertTrue(nearestStop(places, fsktmStop.lat + 0.0013, fsktmStop.lng)!!.inRange)
        assertFalse(nearestStop(places, fsktmStop.lat + 0.0014, fsktmStop.lng)!!.inRange)
    }

    @Test
    fun noBusStopsGivesNothing() = assertNull(nearestStop(listOf(faculty), 3.128, 101.65))

    @Test
    fun oldOrRoughPositionsAreNotUsed() {
        val now = 1_000_000L
        assertTrue(LocationSample(3.128, 101.65, 12f, now - 2_000).goodForCheckIn(now))
        assertFalse(LocationSample(3.128, 101.65, 12f, now - 60_000).goodForCheckIn(now))
        assertFalse(LocationSample(3.128, 101.65, 80f, now).goodForCheckIn(now))
    }
}
