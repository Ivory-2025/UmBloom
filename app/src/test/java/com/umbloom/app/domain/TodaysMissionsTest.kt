package com.umbloom.app.domain

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import org.junit.Assert.assertEquals
import org.junit.Test

class TodaysMissionsTest {

    private fun mission(id: String, cycle: MissionCycle = MissionCycle.DAILY, active: Boolean = true) = Mission(
        id = id, title = id, description = "", category = MissionCategory.WALKING, cycle = cycle,
        xpReward = 30, targetAmount = 3000.0, unit = "steps", isActive = active
    )

    private fun row(id: String, status: MissionStatus, progress: Double = 0.0) =
        UserMission(id = "row-$id", userId = "u", missionId = id, status = status, progress = progress)

    @Test
    fun `only active daily missions, finished ones last`() {
        val missions = listOf(
            mission("walk"), mission("bus"),
            mission("ride", cycle = MissionCycle.WEEKLY), mission("hidden", active = false)
        )
        val rows = mapOf("walk" to row("walk", MissionStatus.COMPLETED))
        assertEquals(listOf("bus", "walk"), todaysMissions(missions, rows).map { it.id })
    }

    @Test
    fun `progress label for each state`() {
        val walk = mission("walk")
        assertEquals("Not started", missionProgressLabel(walk, null))
        assertEquals("1,440 / 3,000 steps", missionProgressLabel(walk, row("walk", MissionStatus.ONGOING, 1440.0)))
        assertEquals("Done today", missionProgressLabel(walk, row("walk", MissionStatus.COMPLETED, 3000.0)))
    }

    @Test
    fun `a walk from the map counts only for an ongoing walking mission`() {
        val walk = mission("walk")
        val bus = mission("bus").copy(category = MissionCategory.SHUTTLE_BUS)
        val missions = listOf(bus, walk)
        val busRow = "bus" to row("bus", MissionStatus.ONGOING)
        assertEquals(null, ongoingWalkingMission(missions, mapOf(busRow)))
        assertEquals(null, ongoingWalkingMission(missions, mapOf("walk" to row("walk", MissionStatus.COMPLETED))))
        assertEquals(walk, ongoingWalkingMission(missions, mapOf(busRow, "walk" to row("walk", MissionStatus.ONGOING))))
    }
}
