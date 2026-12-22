package com.umbloom.app.domain

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class MissionCyclesTest {
    // Tuesday 22 December 2026, 08:30 in Malaysia
    private val now = Instant.parse("2026-12-22T00:30:00Z")

    private fun mission(cycle: MissionCycle) = Mission(
        id = "m", title = "Green Commuter", description = "",
        category = MissionCategory.SHUTTLE_BUS, cycle = cycle, xpReward = 40
    )

    private fun row(id: String, status: MissionStatus, started: String, completed: String? = null) =
        UserMission(id, "u", "m", status, startedAt = started, completedAt = completed)

    private fun shown(cycle: MissionCycle, vararg rows: UserMission) =
        currentUserMissions(listOf(mission(cycle)), rows.toList(), now)["m"]?.id

    @Test
    fun cyclesStartAtMalaysiaMidnightAndMonday() {
        assertEquals(Instant.parse("2026-12-21T16:00:00Z"), cycleStart(MissionCycle.DAILY, now))
        assertEquals(Instant.parse("2026-12-20T16:00:00Z"), cycleStart(MissionCycle.WEEKLY, now))
    }

    @Test
    fun dailyMissionFinishedTodayStaysCompleted() {
        val r = row("a", MissionStatus.COMPLETED, "2026-12-21T16:05:00+00:00", "2026-12-21T16:10:00.123456+00:00")
        assertEquals("a", shown(MissionCycle.DAILY, r))
    }

    @Test
    fun dailyMissionFinishedYesterdayIsAvailableAgain() {
        val r = row("a", MissionStatus.COMPLETED, "2026-12-21T15:00:00+00:00", "2026-12-21T15:59:00+00:00")
        assertNull(shown(MissionCycle.DAILY, r))
        assertEquals("a", shown(MissionCycle.WEEKLY, r))
    }

    @Test
    fun ongoingRowWinsWhateverTheOrder() {
        val done = row("done", MissionStatus.COMPLETED, "2026-12-21T17:00:00+00:00", "2026-12-21T18:00:00+00:00")
        val ongoing = row("ongoing", MissionStatus.ONGOING, "2026-12-20T17:00:00+00:00")
        assertEquals("ongoing", shown(MissionCycle.DAILY, done, ongoing))
        assertEquals("ongoing", shown(MissionCycle.DAILY, ongoing, done))
    }
}
