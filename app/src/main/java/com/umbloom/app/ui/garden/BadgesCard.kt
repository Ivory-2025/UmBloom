package com.umbloom.app.ui.garden

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.garden.BadgeInfo
import com.umbloom.app.ui.theme.AmberXpBg
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.Brass
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMist

/** All badges, earned ones first. Tapping one shows how it is earned. */
@Composable
fun BadgesCard(state: GardenUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    var openCode by rememberSaveable { mutableStateOf<String?>(null) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val data = state.data
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Badges", Modifier.weight(1f),
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BotanicalGreenDark
                )
                if (data != null) {
                    Text(
                        "${data.badges.count { it.code in data.earnedBadges }} of ${data.badges.size} earned",
                        fontSize = 12.sp, color = MutedSlate
                    )
                }
            }
            when {
                data != null -> {
                    val open = data.badges.find { it.code == openCode }
                    if (open == null) {
                        Text("Tap a badge to see how to earn it.", fontSize = 12.sp, color = MutedSlate)
                    } else {
                        Surface(shape = MaterialTheme.shapes.small, color = SageMist) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(
                                    if (open.code in data.earnedBadges) "${open.name} · Earned" else open.name,
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BotanicalGreenDark
                                )
                                Text(open.description, fontSize = 13.sp, color = MutedSlate)
                            }
                        }
                    }
                    data.badges.sortedByDescending { it.code in data.earnedBadges }.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { badge ->
                                BadgeMedal(
                                    badge = badge,
                                    earned = badge.code in data.earnedBadges,
                                    onClick = { openCode = if (openCode == badge.code) null else badge.code },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                state.error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Your badges could not be loaded.", Modifier.weight(1f), fontSize = 13.sp, color = MutedSlate)
                    TextButton(onClick = onRetry) { Text("Try again", color = BotanicalGreen) }
                }
                else -> Text("Loading badges…", fontSize = 13.sp, color = MutedSlate)
            }
        }
    }
}

@Composable
private fun BadgeMedal(badge: BadgeInfo, earned: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${badge.name}, ${if (earned) "earned" else "not earned yet"}" }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(60.dp)
                .background(if (earned) AmberXpBg else SageMist, CircleShape)
                .border(2.dp, if (earned) Brass else HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                badgeEmoji(badge.code),
                Modifier.alpha(if (earned) 1f else 0.3f).clearAndSetSemantics {},
                fontSize = 26.sp
            )
        }
        Text(
            badge.name,
            Modifier.clearAndSetSemantics {},
            fontSize = 12.sp, lineHeight = 15.sp,
            fontWeight = if (earned) FontWeight.SemiBold else FontWeight.Normal,
            color = if (earned) BotanicalGreenDark else MutedSlate,
            textAlign = TextAlign.Center
        )
    }
}

private fun badgeEmoji(code: String): String = when (code) {
    "first_walk" -> "👟"
    "first_bus" -> "🚌"
    "streak_7" -> "🔥"
    "walks_10" -> "🥾"
    "co2_5" -> "🌍"
    "level_3" -> "🧭"
    "steps_3000" -> "🚶"
    "steps_5000" -> "🏃"
    "steps_8000" -> "🏔️"
    "steps_10000" -> "🏆"
    else -> "🏅"
}
