package com.umbloom.app.domain

import com.umbloom.app.data.model.Mission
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

private fun parseTime(value: String?): Instant? =
    value?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
