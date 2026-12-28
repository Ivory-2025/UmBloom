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
    fun deadlineIsTonightSundayOrTheEndDate() {
        assertEquals("Today, 11:59 PM", missionDeadline(mission(MissionCycle.DAILY), now))
        val weekly = mission(MissionCycle.WEEKLY)
        assertEquals("Sunday 27 Dec, 11:59 PM", missionDeadline(weekly, now))
        assertEquals("Thursday 24 Dec, 11:59 PM", missionDeadline(weekly.copy(endDate = "2026-12-24"), now))
        assertEquals("Ended on Sunday 20 Dec", missionDeadline(weekly.copy(endDate = "2026-12-20"), now))
        assertEquals("Today, 11:59 PM", missionDeadline(weekly.copy(category = MissionCategory.STREAK), now))
        // 27 December 23:30 in Malaysia is still the same week
        assertEquals("Today, 11:59 PM", missionDeadline(weekly, Instant.parse("2026-12-27T15:30:00Z")))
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

    @Test
    fun dailyStepsStartFromZeroEachDay() {
        val steps = mission(MissionCycle.DAILY).copy(category = MissionCategory.WALKING, unit = "steps")
        fun progress(m: Mission, started: String) = currentUserMissions(
            listOf(m), listOf(row("a", MissionStatus.ONGOING, started).copy(progress = 1200.0)), now
        )["m"]!!.progress
        assertEquals(0.0, progress(steps, "2026-12-21T15:00:00+00:00"), 0.0)
        assertEquals(1200.0, progress(steps, "2026-12-21T17:00:00+00:00"), 0.0)
        assertEquals(1200.0, progress(steps.copy(unit = "km"), "2026-12-21T15:00:00+00:00"), 0.0)

        // The special challenge counts from Monday 21 December
        val special = steps.copy(category = MissionCategory.SPECIAL, cycle = MissionCycle.WEEKLY, unit = "trips")
        assertEquals(0.0, progress(special, "2026-12-20T15:00:00+00:00"), 0.0)
        assertEquals(1200.0, progress(special, "2026-12-20T17:00:00+00:00"), 0.0)
    }

    @Test
    fun streakMissionFollowsTheCurrentStreak() {
        val streak = mission(MissionCycle.WEEKLY).copy(category = MissionCategory.STREAK, targetAmount = 7.0)
        fun at(days: Int) = withStreakProgress(emptyMap(), listOf(streak), days)["m"]
        assertNull(at(0))
        assertEquals(3.0, at(3)!!.progress, 0.0)
        assertEquals(MissionStatus.ONGOING, at(6)!!.status)
        assertEquals(MissionStatus.COMPLETED, at(7)!!.status)
        assertEquals(1.0, at(8)!!.progress, 0.0)
        assertEquals(MissionStatus.COMPLETED, at(14)!!.status)
    }

    @Test
    fun brokenStreakHidesOldProgressAndLeavesOtherMissionsAlone() {
        val streak = mission(MissionCycle.WEEKLY).copy(id = "s", category = MissionCategory.STREAK, targetAmount = 7.0)
        val rows = mapOf(
            "s" to row("old", MissionStatus.ONGOING, "2026-12-18T01:00:00+00:00"),
            "m" to row("other", MissionStatus.ONGOING, "2026-12-18T01:00:00+00:00")
        )
        val shown = withStreakProgress(rows, listOf(streak, mission(MissionCycle.DAILY)), 0)
        assertEquals(setOf("m"), shown.keys)
    }
}
