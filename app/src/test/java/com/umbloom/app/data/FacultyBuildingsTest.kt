package com.umbloom.app.data

import com.umbloom.app.util.GeoUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FacultyBuildingsTest {

    private val lines = File("src/main/assets/faculty_buildings.csv").readLines()
    private val pins = File("src/main/assets/locations.csv").readLines().drop(1)
        .map { it.split(",") }.associate { it[0] to (it[3].toDouble() to it[4].toDouble()) }

    @Test
    fun `every line is read and lies near the pin of its faculty`() {
        val codes = lines.drop(1).map { it.substringBefore(",") }.toSet()
        val points = codes.associateWith { parseFacultyBuildings(lines.asSequence(), it) }
        assertEquals(lines.size - 1, points.values.sumOf { it.size })
        points.forEach { (code, buildings) ->
            val (lat, lng) = pins.getValue(code)
            buildings.forEach {
                assertTrue(code, GeoUtils.haversineM(lat, lng, it.lat, it.lng) < 500)
                assertTrue(code, it.radiusM in 30.0..70.0)
            }
        }
    }

    @Test
    fun `the Chemistry building belongs to the Faculty of Science`() {
        val science = parseFacultyBuildings(lines.asSequence(), "FOS")
        assertTrue(science.any { GeoUtils.haversineM(3.126173, 101.654015, it.lat, it.lng) <= it.radiusM })
    }

    @Test
    fun `a college has no extra buildings`() {
        assertTrue(parseFacultyBuildings(lines.asSequence(), "KK8").isEmpty())
    }
}
