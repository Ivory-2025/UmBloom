package com.umbloom.app.domain

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import java.util.Locale

/** The active daily missions, with the ones already done today at the end. */
fun todaysMissions(missions: List<Mission>, userMissions: Map<String, UserMission>): List<Mission> =
    missions
        .filter { it.isActive && it.cycle == MissionCycle.DAILY }
        .sortedBy { userMissions[it.id]?.status == MissionStatus.COMPLETED }

/** The walking mission in progress, so a walk started from the map counts towards it too. */
fun ongoingWalkingMission(missions: List<Mission>, userMissions: Map<String, UserMission>): Mission? =
    missions.firstOrNull {
        it.category == MissionCategory.WALKING && userMissions[it.id]?.status == MissionStatus.ONGOING
    }

/** For example "Not started", "1,440 / 3,000 steps" or "Done today". */
fun missionProgressLabel(mission: Mission, userMission: UserMission?): String = when (userMission?.status) {
    MissionStatus.COMPLETED -> "Done today"
    MissionStatus.ONGOING ->
        "${amount(userMission.progress)} / ${amount(mission.targetAmount)} ${mission.unit}"
    else -> "Not started"
}

private fun amount(value: Double): String =
    if (value % 1.0 == 0.0) String.format(Locale.US, "%,.0f", value)
    else String.format(Locale.US, "%,.1f", value)
