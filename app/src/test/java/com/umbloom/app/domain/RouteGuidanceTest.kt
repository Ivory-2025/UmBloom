package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteGuidanceTest {
    private val start = RoutePoint(3.1200, 101.6500)
    private val corner = RoutePoint(3.1210, 101.6500)
    private val end = RoutePoint(3.1210, 101.6510)
    private val steps = listOf(
        RouteStep(Turn.START, "Walk north", 0.0),
        RouteStep(Turn.RIGHT, "Turn right", 111.0),
        RouteStep(Turn.ARRIVE, "Arrive", 222.0)
    )
    private val route = WalkingRoute(listOf(start, corner, end), 222.0, 160.0, steps)

    @Test
    fun lineIsCutWhereTheUserIs() {
        val (walked, ahead) = route.splitAt(55.5)
        assertEquals(listOf(start), walked.dropLast(1))
        assertEquals(3.1205, walked.last().lat, 0.00001)
        assertEquals(walked.last(), ahead.first())
        assertEquals(listOf(corner, end), ahead.drop(1))
    }

    @Test
    fun nothingIsWalkedAtTheStartAndEverythingAtTheEnd() {
        assertEquals(emptyList<RoutePoint>() to route.points, route.splitAt(0.0))
        val (walked, ahead) = route.splitAt(500.0)
        assertEquals(end.lng, walked.last().lng, 0.000001)
        assertTrue(ahead.all { kotlin.math.abs(it.lng - end.lng) < 0.000001 })
    }

    @Test
    fun oneInstructionFollowsTheOther() {
        assertEquals("Turn right", route.stepAfter(steps[0])?.text)
        assertNull(route.stepAfter(steps[2]))
        assertNull(route.stepAfter(RouteStep(Turn.LEFT, "From an older route", 10.0)))
    }

    @Test
    fun headingIsMeasuredFromNorth() {
        assertEquals(0f, headingBetween(start, corner), 0.1f)
        assertEquals(90f, headingBetween(corner, end), 0.1f)
        assertEquals(180f, headingBetween(corner, start), 0.1f)
        assertEquals(270f, headingBetween(end, corner), 0.1f)
    }
}
