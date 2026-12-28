package com.umbloom.app.domain

import com.umbloom.app.data.location.LocationSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class TrackingSessionTest {

    private val lat = 3.1200
    private val lng = 101.6500

    /** A point [north] and [east] metres from the start, [second] seconds into the walk. */
    private fun at(second: Int, north: Double, east: Double = 0.0, accuracy: Float = 8f) =
        LocationSample(lat + north / 111_195.0, lng + east / 111_030.0, accuracy, second * 1000L)

    @Test
    fun `small GPS drift while standing still adds no distance`() {
        val session = TrackingSession()
        repeat(300) { session.onSample(at(it, 4 * sin(it / 5.0), 4 * cos(it / 7.0))) }
        assertEquals(0.0, session.distanceM, 0.0)
    }

    @Test
    fun `large GPS drift without new steps adds no distance`() {
        val session = TrackingSession()
        repeat(300) { session.onSample(at(it, 25 * sin(it / 40.0)), steps = 0) }
        assertEquals(0.0, session.distanceM, 0.0)
    }

    @Test
    fun `a real walk keeps its distance`() {
        val session = TrackingSession()
        for (s in 0..600) session.onSample(at(s, 1.3 * s), steps = (s * 1.8).toInt())
        assertEquals(780.0, session.distanceM, 12.0)
        assertEquals(600L, session.elapsedSec)
    }

    @Test
    fun `steps that arrive late do not lose distance`() {
        val session = TrackingSession()
        for (s in 0..600) session.onSample(at(s, 1.3 * s), steps = ((s - s % 10) * 1.8).toInt())
        assertEquals(780.0, session.distanceM, 25.0)
    }

    @Test
    fun `a ride without step counting keeps its distance`() {
        val session = TrackingSession()
        for (s in 0..200) session.onSample(at(s, 4.0 * s))
        assertEquals(800.0, session.distanceM, 13.0)
    }

    @Test
    fun `arrival and the distance to go`() {
        val session = TrackingSession(listOf(building(100.0)))
        assertFalse(session.onSample(at(0, 0.0)))
        assertEquals(100.0, session.remainingM!!, 1.0)
        assertFalse(session.onSample(at(60, 80.0)))
        assertFalse(session.onSample(at(61, 82.0)))
        assertTrue(session.onSample(at(62, 84.0)))
    }

    private fun building(north: Double) = ArrivalPoint(lat + north / 111_195.0, lng, 30.0)

    @Test
    fun `any building of the faculty counts as arriving`() {
        val session = TrackingSession(listOf(building(900.0), building(100.0)))
        assertFalse(session.onSample(at(0, 0.0)))
        assertFalse(session.onSample(at(60, 80.0)))
        assertFalse(session.onSample(at(61, 82.0)))
        assertTrue(session.onSample(at(62, 84.0)))
    }

    @Test
    fun `starting at one building does not end a walk to another`() {
        val session = TrackingSession(listOf(building(0.0), building(300.0)))
        for (s in 0..200) assertFalse(session.onSample(at(s, 1.3 * s)))
        assertEquals(40.0, session.remainingM!!, 1.0)
        assertTrue((201..220).any { session.onSample(at(it, 1.3 * it)) })
    }

    @Test
    fun `weak GPS next to a building still notices the arrival but adds no distance`() {
        val session = TrackingSession(listOf(building(100.0)))
        for (s in 0..45) session.onSample(at(s, 1.3 * s))
        val walked = session.distanceM
        assertFalse(session.onSample(at(60, 80.0, accuracy = 30f)))
        assertFalse(session.onSample(at(61, 82.0, accuracy = 30f)))
        assertTrue(session.onSample(at(62, 84.0, accuracy = 30f)))
        assertEquals(walked, session.distanceM, 0.0)
    }

    @Test
    fun `very weak GPS never counts as arriving`() {
        val session = TrackingSession(listOf(building(100.0)))
        session.onSample(at(0, 0.0))
        for (s in 60..80) assertFalse(session.onSample(at(s, 100.0, accuracy = 60f)))
    }
}
