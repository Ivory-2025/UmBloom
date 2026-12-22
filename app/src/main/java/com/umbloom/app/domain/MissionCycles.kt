package com.umbloom.app.domain

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import java.time.DayOfWeek
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

private val MALAYSIA: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")

/** Start of the current cycle: midnight today, or Monday for weekly missions, in Malaysia time. */
fun cycleStart(cycle: MissionCycle, now: Instant): Instant {
    val today = now.atZone(MALAYSIA).toLocalDate()
    val firstDay = when (cycle) {
        MissionCycle.DAILY -> today
        MissionCycle.WEEKLY -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    return firstDay.atStartOfDay(MALAYSIA).toInstant()
}

/**
 * The row to show for each mission: the ongoing one, otherwise the newest finished one.
 * A mission finished in an earlier cycle is left out, so it can be started again.
 */
fun currentUserMissions(
    missions: List<Mission>,
    userMissions: List<UserMission>,
    now: Instant = Instant.now()
): Map<String, UserMission> {
    val cycles = missions.associate { it.id to it.cycle }
    return userMissions
        .filter { row ->
            val cycle = cycles[row.missionId]
            val finishedAt = parseTime(row.completedAt ?: row.startedAt)
            row.status == MissionStatus.ONGOING || cycle == null || finishedAt == null ||
                finishedAt >= cycleStart(cycle, now)
        }
        .groupBy { it.missionId }
        .mapValues { (_, rows) ->
            val newestFirst = rows.sortedByDescending { parseTime(it.startedAt) ?: Instant.MIN }
            newestFirst.firstOrNull { it.status == MissionStatus.ONGOING } ?: newestFirst.first()
        }
}

/**
 * Streak missions follow the current streak instead of a stored row, so a missed day shows
 * straight away. Days count in blocks (day 8 is day 1 of the next 7), as on the server.
 */
fun withStreakProgress(
    userMissions: Map<String, UserMission>,
    missions: List<Mission>,
    streakDays: Int
): Map<String, UserMission> {
    val result = userMissions.toMutableMap()
    missions.filter { it.category == MissionCategory.STREAK }.forEach { mission ->
        val target = mission.targetAmount.toInt()
        if (streakDays <= 0 || target <= 0) {
            result.remove(mission.id)
        } else {
            val day = (streakDays - 1) % target + 1
            result[mission.id] = UserMission(
                id = "streak-${mission.id}",
                userId = "",
                missionId = mission.id,
                status = if (day == target) MissionStatus.COMPLETED else MissionStatus.ONGOING,
                progress = day.toDouble()
            )
        }
    }
    return result
}

private fun parseTime(value: String?): Instant? =
    value?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
