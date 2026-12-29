package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class XpHistoryTest {

    private val morning = Instant.parse("2026-12-28T01:00:00.123456Z")
    private val noon = Instant.parse("2026-12-28T04:00:00Z")

    private fun mission(title: String, category: String, unit: String, xp: Int, at: Instant) =
        XpMission(title, category, unit, xp, at)

    @Test
    fun `newest first and the sum matches the total`() {
        val history = buildXpHistory(
            listOf(XpTrip("walking", 640.0, 30, morning), XpTrip("shuttle_bus", 0.0, 25, noon)),
            listOf(mission("Daily Steps", "walking", "steps", 20, morning)),
            totalXp = 75
        )
        assertEquals(listOf("Shuttle bus check-in", "Walk", "Daily Steps"), history.entries.map { it.title })
        assertEquals(0, history.otherXp)
    }

    @Test
    fun `a mission completed by a trip is not counted twice`() {
        val history = buildXpHistory(
            listOf(
                XpTrip("walking", 900.0, 30, morning),
                XpTrip("cycling", 5000.0, 30, noon),
                XpTrip("shuttle_bus", 0.0, 25, noon.plusSeconds(60))
            ),
            listOf(
                mission("Walking Warrior", "walking", "km", 30, morning),
                mission("Cycle Explorer", "cycling", "km", 30, noon),
                mission("Green Commuter", "shuttle_bus", "times", 25, noon.plusSeconds(60))
            ),
            totalXp = 85
        )
        assertEquals(3, history.entries.size)
        assertEquals(0, history.otherXp)
    }

    @Test
    fun `a distance mission completed by phone steps pays itself`() {
        val history = buildXpHistory(
            listOf(XpTrip("walking", 200.0, 30, morning)),
            listOf(mission("Walking Warrior", "walking", "km", 30, noon)),
            totalXp = 60
        )
        assertEquals(60, history.entries.sumOf { it.xp })
    }

    @Test
    fun `streak and special missions pay on top of the trip`() {
        val history = buildXpHistory(
            listOf(XpTrip("walking", 500.0, 30, morning)),
            listOf(
                mission("Seven-Day Eco Streak", "streak", "days", 100, morning),
                mission("Car-Free Champion", "special", "trips", 150, morning)
            ),
            totalXp = 280
        )
        assertEquals(280, history.entries.sumOf { it.xp })
    }

    @Test
    fun `XP that nothing explains is shown as other`() {
        assertEquals(40, buildXpHistory(listOf(XpTrip("walking", 500.0, 30, morning)), emptyList(), 70).otherXp)
        assertEquals(0, buildXpHistory(listOf(XpTrip("walking", 500.0, 30, morning)), emptyList(), 0).otherXp)
    }

    @Test
    fun `a trip without XP says why`() {
        val details = buildXpHistory(
            listOf(XpTrip("walking", 60.0, 0, noon), XpTrip("walking", 700.0, 0, morning)), emptyList(), 0
        ).entries.map { it.detail }
        assertEquals(listOf("60 m · too short for XP", "700 m · recorded without XP"), details)
    }
}
