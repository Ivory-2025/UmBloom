package com.umbloom.app.data.route

import com.umbloom.app.domain.Turn
import com.umbloom.app.domain.progressAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingRouteTest {

    // 222 m north, then 222 m east. 0.001 degrees is about 111 m here.
    private fun body(code: String = "Ok", snap: Int = 5) = """
        {"code":"$code","waypoints":[{"distance":$snap,"name":""},{"distance":3}],
         "routes":[{"distance":444,"duration":320,"weight":1,
          "geometry":{"type":"LineString","coordinates":[[101.65,3.12],[101.65,3.122],[101.652,3.122]]},
          "legs":[{"steps":[
            {"distance":100,"name":"Jalan Universiti","maneuver":{"type":"depart","bearing_after":2,"location":[101.65,3.12]}},
            {"distance":122,"name":"","maneuver":{"type":"new name","modifier":"straight"}},
            {"distance":222,"name":"Lingkungan Budi","maneuver":{"type":"end of road","modifier":"right"}},
            {"distance":0,"name":"","maneuver":{"type":"arrive"}}]}]}]}"""

    private val route = parseWalkingRoute(body(), "FSKTM")!!

    @Test
    fun `reads the line and writes the steps in plain English`() {
        assertEquals(3, route.points.size)
        assertEquals(3.12, route.points.first().lat, 0.0)
        assertEquals(
            listOf("Walk north on Jalan Universiti", "Turn right onto Lingkungan Budi", "Arrive at FSKTM"),
            route.steps.map { it.text }
        )
        assertEquals(listOf(0.0, 222.0, 444.0), route.steps.map { it.atM })
    }

    @Test
    fun `crossing to another path is not two turns`() {
        val crossing = body().replace(
            """{"distance":122,"name":"","maneuver":{"type":"new name","modifier":"straight"}}""",
            """{"distance":4,"name":"","maneuver":{"type":"turn","modifier":"right"}},
               {"distance":118,"name":"Lingkaran Wawasan","maneuver":{"type":"turn","modifier":"left"}}"""
        )
        assertEquals("Continue onto Lingkaran Wawasan", parseWalkingRoute(crossing, "FSKTM")!!.steps[1].text)
        assertEquals(4, parseWalkingRoute(crossing, "FSKTM")!!.steps.size)
    }

    @Test
    fun `a ride says ride, and where to push the bicycle`() {
        val ride = body().replace(
            """{"distance":222,"name":"Lingkungan Budi","maneuver":{"type":"end of road","modifier":"right"}}""",
            """{"distance":22,"name":"Lingkungan Budi","mode":"pushing bike","maneuver":{"type":"end of road","modifier":"right"}},
               {"distance":200,"name":"Lingkungan Budi","mode":"cycling","maneuver":{"type":"notification","modifier":"slight right"}}"""
        )
        assertEquals(
            listOf(
                "Ride north on Jalan Universiti", "Push your bike: turn right onto Lingkungan Budi", "Arrive at FSKTM"
            ),
            parseWalkingRoute(ride, "FSKTM", cycling = true)!!.steps.map { it.text }
        )
    }

    @Test
    fun `no route, or a place far from any path, gives nothing`() {
        assertNull(parseWalkingRoute(body(code = "NoRoute"), "FSKTM"))
        assertNull(parseWalkingRoute(body(snap = 250), "FSKTM"))
        assertNull(parseWalkingRoute("{}", "FSKTM"))
    }

    @Test
    fun `the next step and the time left follow the user`() {
        val start = route.progressAt(3.12, 101.65)
        assertEquals(444.0, start.remainingM, 1.0)
        assertEquals(Turn.RIGHT, start.nextStep?.turn)
        assertEquals(222.0, start.toNextStepM, 2.0)

        val halfway = route.progressAt(3.122, 101.651)
        assertEquals(111.0, halfway.remainingM, 2.0)
        assertEquals(80.0, halfway.remainingSec, 2.0)
        assertEquals(Turn.ARRIVE, halfway.nextStep?.turn)

        assertEquals(Turn.ARRIVE, route.progressAt(3.122, 101.652).nextStep?.turn)
    }

    @Test
    fun `gps drift stays on the route but a wrong turn does not`() {
        val drift = route.progressAt(3.121, 101.6502)
        assertFalse(drift.offRoute)
        assertEquals(22.0, drift.offRouteM, 1.0)
        assertTrue(route.progressAt(3.121, 101.649).offRoute)
    }
}
