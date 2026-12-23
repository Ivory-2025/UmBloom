package com.umbloom.app.ui.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbloom.app.BuildConfig
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.rejectionText

@Composable
fun WalkingResultScreen(
    outcome: SessionOutcome,
    missionId: String?,
    isSubmitting: Boolean,
    receipt: ActivityReceipt?,
    error: String?,
    doneLabel: String,
    onSubmit: () -> Unit,
    onRetryWalk: () -> Unit,
    onDone: () -> Unit
) {
    // A replayed route can be submitted in debug builds only (tests and the demo video).
    val replayBlocked = outcome.replayed && !BuildConfig.DEBUG
    val trip = if (outcome.cycling) "ride" else "walk"
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            if (outcome.arrived) "Destination reached" else "${trip.replaceFirstChar { it.uppercase() }} ended before arrival",
            style = MaterialTheme.typography.headlineSmall
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${trip.replaceFirstChar { it.uppercase() }} summary", style = MaterialTheme.typography.titleMedium)
                Text("Distance: ${outcome.result.distanceM.toInt()} m")
                Text("Duration: ${outcome.result.durationSec} s")
                if (!outcome.cycling) Text(if (outcome.stepsAvailable || outcome.replayed) "Steps: ${outcome.steps}" else "Steps unavailable")
                if (outcome.replayed) Text(if (outcome.cycling) "Debug replay" else "Debug replay (simulated steps)", color = MaterialTheme.colorScheme.secondary)
            }
        }
        when {
            receipt?.accepted == true -> ActivityRewards(receipt)
            receipt != null -> {
                Text("Activity was not accepted", style = MaterialTheme.typography.titleMedium)
                Text(rejectionText(receipt.reason))
            }
            replayBlocked -> Text("Debug replay. Replays can only be submitted from a debug build.")
            !outcome.arrived -> Text("Reach the destination to submit this mission.")
            missionId == null -> Text("This $trip was not linked to a mission, so it does not count. Start one under Missions first.")
            !outcome.stepsAvailable && !outcome.replayed && !outcome.cycling ->
                Text("Step data was unavailable. Allow physical activity access and try another walk.")
            outcome.result.durationSec <= 0 -> Text("The $trip needs a measurable duration.")
            else -> {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = onSubmit, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                    if (isSubmitting) CircularProgressIndicator()
                    else Text(if (error == null) "Submit activity" else "Try submitting again")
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
        receipt.xpAwarded?.let { Text("XP earned: +$it") }
        if (receipt.streakBonusXp > 0) Text("Streak bonus: +${receipt.streakBonusXp} XP")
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
