package com.umbloom.app.ui.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.rejectionText

@Composable
fun WalkingResultScreen(
    outcome: SessionOutcome,
    isSubmitting: Boolean,
    receipt: ActivityReceipt?,
    error: String?,
    doneLabel: String,
    onRetrySave: () -> Unit,
    onRetryWalk: () -> Unit,
    onDone: () -> Unit
) {
    val trip = if (outcome.cycling) "ride" else "walk"
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            if (outcome.arrived) "Destination reached" else "${trip.replaceFirstChar { it.uppercase() }} finished",
            style = MaterialTheme.typography.headlineSmall
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${trip.replaceFirstChar { it.uppercase() }} summary", style = MaterialTheme.typography.titleMedium)
                Text("Distance: ${outcome.result.distanceM.toInt()} m")
                Text("Duration: ${outcome.result.durationSec} s")
                if (!outcome.cycling) Text(if (outcome.stepsAvailable) "Steps: ${outcome.steps}" else "Steps unavailable")
            }
        }
        when {
            receipt?.accepted == true -> ActivityRewards(receipt)
            receipt != null -> {
                Text("Activity was not accepted", style = MaterialTheme.typography.titleMedium)
                Text(rejectionText(receipt.reason))
            }
            !outcome.stepsAvailable && !outcome.cycling ->
                Text("Step data was unavailable. Allow physical activity access and try another walk.")
            outcome.result.durationSec <= 0 -> Text("The $trip needs a measurable duration.")
            else -> {
                // The trip saves itself, so there is only a button when that failed
                if (error == null || isSubmitting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Text("Saving your $trip…")
                    }
                } else {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetrySave, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
            }
        }
        if (receipt?.accepted != true) {
            OutlinedButton(onClick = onRetryWalk, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                Text("Start another $trip")
            }
        }
        Button(onClick = onDone, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(doneLabel)
        }
    }
}

/** XP, CO2, streak, level-up, unlocks and an eco tip (FR4.5). Shared with the shuttle check-in. */
@Composable
fun ActivityRewards(receipt: ActivityReceipt) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Activity accepted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        receipt.missionsCompleted.forEach { Text("Mission completed: $it", fontWeight = FontWeight.Bold) }
        receipt.xpAwarded?.let {
            Text(
                when {
                    it > 0 -> "XP earned: +$it"
                    receipt.shortWalk -> "Your steps are added to your missions. A walk of 100 m and 1 minute or more also earns XP."
                    else -> "Trip recorded. You already earned XP for 3 walks or rides today."
                }
            )
        }
        if (receipt.streakBonusXp > 0) Text("Streak bonus: +${receipt.streakBonusXp} XP")
        if (receipt.missionBonusXp > 0) Text("Mission bonus: +${receipt.missionBonusXp} XP")
        receipt.totalXp?.let { Text("Total XP: $it") }
        receipt.co2SavedKg?.takeIf { it > 0 }?.let { Text("CO₂ saved: ${"%.2f".format(it)} kg") }
        receipt.streakDays?.let { Text("Streak: $it day(s)") }
        if (receipt.leveledUp) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))) {
                Text(
                    "Level up! Level ${receipt.oldLevel} → Level ${receipt.newLevel}",
                    Modifier.padding(12.dp),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (receipt.badgesUnlocked.isNotEmpty()) {
            Text("Badges unlocked: ${receipt.badgesUnlocked.joinToString { it.replace('_', ' ') }}")
        }
        if (receipt.plantsUnlocked.isNotEmpty()) {
            Text("New plants for your garden: ${receipt.plantsUnlocked.joinToString { it.replace('_', ' ') }}")
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))) {
            Text(
                "Eco tip: every 1 km you walk or cycle instead of driving saves about 0.17 kg of CO₂.",
                Modifier.padding(12.dp)
            )
        }
    }
}
