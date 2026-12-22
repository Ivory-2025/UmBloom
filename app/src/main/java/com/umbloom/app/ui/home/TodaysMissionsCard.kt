package com.umbloom.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.domain.missionProgressLabel
import com.umbloom.app.domain.todaysMissions
import com.umbloom.app.ui.mission.MissionUiState
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMistBorder

/** The daily missions with today's progress (FR5.2). Tapping one opens its details. */
@Composable
fun TodaysMissionsCard(
    state: MissionUiState,
    onOpenMission: (String) -> Unit,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    HomeCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Today's missions",
                Modifier.weight(1f),
                fontWeight = FontWeight.Bold,
                color = CharcoalText
            )
            TextButton(onClick = onSeeAll) { Text("See all", color = BotanicalGreen) }
        }

        val missions = todaysMissions(state.missions, state.userMissions)
        when {
            missions.isNotEmpty() -> missions.forEach { mission ->
                MissionRow(mission, state.userMissions[mission.id], onClick = { onOpenMission(mission.id) })
            }
            state.errorMessage != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Missions could not be loaded.", Modifier.weight(1f), fontSize = 13.sp, color = MutedSlate)
                TextButton(onClick = onRetry) { Text("Try again", color = BotanicalGreen) }
            }
            state.isLoading -> Text("Loading missions…", fontSize = 13.sp, color = MutedSlate)
            else -> Text("No daily missions right now.", fontSize = 13.sp, color = MutedSlate)
        }
    }
}

@Composable
private fun MissionRow(mission: Mission, userMission: UserMission?, onClick: () -> Unit) {
    val done = userMission?.status == MissionStatus.COMPLETED
    val fraction = when {
        done -> 1f
        mission.targetAmount > 0 -> ((userMission?.progress ?: 0.0) / mission.targetAmount).toFloat().coerceIn(0f, 1f)
        else -> 0f
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (done) "✅" else mission.category.emoji(), fontSize = 22.sp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(mission.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = CharcoalText)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = BotanicalGreen,
                trackColor = SageMistBorder
            )
            Text(missionProgressLabel(mission, userMission), fontSize = 12.sp, color = MutedSlate)
        }
        Text("+${mission.xpReward} XP", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BotanicalGreen)
    }
}

private fun MissionCategory.emoji(): String = when (this) {
    MissionCategory.WALKING -> "🚶"
    MissionCategory.CYCLING -> "🚲"
    MissionCategory.SHUTTLE_BUS -> "🚌"
    MissionCategory.STREAK -> "🔥"
    MissionCategory.SPECIAL -> "⭐"
}
