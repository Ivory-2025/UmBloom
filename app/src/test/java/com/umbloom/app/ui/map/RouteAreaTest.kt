package com.umbloom.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteAreaTest {

    @Test
    fun `leaves room for the search bar and the panel`() {
        val (north, south) = edgesAroundRoute(3.130, 3.120, 0.001, mapWidth = 392f, mapHeight = 640f)
        assertEquals(168.0 / 640, (north - 3.130) / (north - south), 0.01)
        assertEquals(290.0 / 640, (3.120 - south) / (north - south), 0.01)
    }

    @Test
    fun `a wide route is moved up too`() {
        val (north, south) = edgesAroundRoute(3.1201, 3.1200, 0.010, mapWidth = 392f, mapHeight = 640f)
        assertTrue((north + south) / 2 < 3.1200)
    }

    @Test
    fun `a map that is not measured yet changes nothing`() {
        assertEquals(3.130 to 3.120, edgesAroundRoute(3.130, 3.120, 0.001, 0f, 0f))
    }
}
