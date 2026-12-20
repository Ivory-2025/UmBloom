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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.ui.theme.WarmCreamBg

@Composable
fun WalkingResultScreen(
    outcome: SessionOutcome,
    missionId: String?,
    isSubmitting: Boolean,
    receipt: ActivityReceipt?,
    error: String?,
    onSubmit: () -> Unit,
    onRetryWalk: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            if (outcome.arrived) "Destination reached" else "Walk ended before arrival",
            style = MaterialTheme.typography.headlineSmall
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Walk summary", style = MaterialTheme.typography.titleMedium)
                Text("Distance: ${outcome.result.distanceM.toInt()} m")
                Text("Duration: ${outcome.result.durationSec} s")
                Text(if (outcome.stepsAvailable || outcome.replayed) "Steps: ${outcome.steps}" else "Steps unavailable")
            }
        }
        when {
            outcome.replayed -> Text("Debug replay. This walk will not be submitted.")
            receipt?.accepted == true -> {
                Text("Activity accepted", style = MaterialTheme.typography.titleMedium)
                receipt.xpAwarded?.let { Text("XP earned: $it") }
                receipt.co2SavedKg?.let { Text("CO₂ saved: ${"%.2f".format(it)} kg") }
                receipt.streakDays?.let { Text("Streak: $it days") }
            }
            receipt != null -> {
                Text("Activity was not accepted", style = MaterialTheme.typography.titleMedium)
                Text(when (receipt.reason) {
                    "zero_steps" -> "Too few steps were recorded."
                    "car_speed" -> "The recorded speed was above the walking limit."
                    "too_short" -> "The walk was too short."
                    "duplicate" -> "A similar activity was recently recorded."
                    "daily_cap" -> "The daily activity limit was reached."
                    else -> "Reason: ${receipt.reason ?: "Unavailable"}"
                })
            }
            !outcome.arrived -> Text("Reach the destination to submit this mission.")
            missionId == null -> Text("This walk was not linked to a mission.")
            !outcome.stepsAvailable -> Text("Step data was unavailable. Allow physical activity access and try another walk.")
            outcome.result.durationSec <= 0 -> Text("The walk needs a measurable duration.")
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
                Text("Start another walk")
            }
        }
        Button(onClick = onDone, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
            Text(if (missionId == null) "Back to map" else "Back to mission")
        }
    }
}
