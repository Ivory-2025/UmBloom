package com.umbloom.app.ui.map

import com.umbloom.app.data.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceStyleTest {
    private fun place(name: String, type: String = "faculty", code: String = "X") = Place(code, name, type, 3.12, 101.65)

    @Test
    fun shortNamesFitOnTheMap() {
        assertEquals("FSKTM", place("Faculty of Computer Science and Information Technology (FSKTM)").shortName)
        assertEquals("Law", place("Faculty of Law").shortName)
        assertEquals("UM Central", place("UM Central (bus hub)").shortName)
        assertEquals("Library / UM Central", place("Bus stop - Library / UM Central").shortName)
    }

    @Test
    fun everyTypeHasAGroup() {
        assertEquals(PlaceGroup.FACULTY, place("A", "academy").group)
        assertEquals(PlaceGroup.RECYCLING, place("A", "recycling_point").group)
        assertEquals(PlaceGroup.OTHER, place("A", "something_new").group)
    }

    @Test
    fun searchMatchesNameCodeAndKind() {
        val stop = place("Bus stop - KK5", "bus_stop", "BUS_KK5")
        assertTrue(stop.matches(" kk5 "))
        assertTrue(stop.matches("shuttle"))
        assertFalse(stop.matches("law"))
    }

    @Test
    fun distancesAreReadable() {
        assertEquals("340 m", distanceText(347.0))
        assertEquals("1.4 km", distanceText(1412.0))
    }
}
