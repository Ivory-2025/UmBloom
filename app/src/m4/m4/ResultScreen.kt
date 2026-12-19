package com.umbloom.ui.m4

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Data class matching submit_activity / checkin_bus merged JSON
data class ActivityResult(
    val accepted: Boolean,
    val reason: String? = null,
    val activityId: String? = null,
    val co2SavedKg: Double = 0.0,
    val xpAwarded: Int = 0,
    val totalXp: Int = 0,
    val oldLevel: Int = 0,
    val newLevel: Int = 0,
    val leveledUp: Boolean = false,
    val badgesUnlocked: List<String> = emptyList(),
    val plantsUnlocked: List<String> = emptyList(),
    val currentStreak: Int = 0,
    val streakUpdated: Boolean = false,
    val ecoTip: String = defaultEcoTip()
)

fun defaultEcoTip(): String =
    "Tip: Walking just 1 km saves about 0.17 kg CO2 — that's the same as charging your phone 20 times!"

@Composable
fun ResultScreen(
    result: ActivityResult,
    onDone: () -> Unit = {}
) {
    val scroll = rememberScrollState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Activity Result") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status banner
            if (result.accepted) {
                Text(
                    text = "✅ Verified!",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2E7D32)
                )
            } else {
                Text(
                    text = "❌ Not Accepted",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = reasonText(result.reason),
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(24.dp))

            if (result.accepted) {
                // Stats cards
                StatCard("Distance", "${"%.2f".format(result.co2SavedKg * 1000 / 170)} m")
                StatCard("CO₂ Saved", "${"%.3f".format(result.co2SavedKg)} kg")
                StatCard("XP Earned", "+${result.xpAwarded} XP")
                StatCard("Total XP", "${result.totalXp} XP")
                if (result.currentStreak > 0) {
                    StatCard("Streak", "${result.currentStreak} day(s) 🔥")
                }

                if (result.leveledUp) {
                    Spacer(Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFF8E1)
                        )
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("🎉 Level Up!", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Level ${result.oldLevel} → Level ${result.newLevel}")
                        }
                    }
                }

                if (result.badgesUnlocked.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("🏅 Badges Unlocked", fontWeight = FontWeight.Bold)
                    result.badgesUnlocked.forEach { b ->
                        Text("• $b")
                    }
                }

                if (result.plantsUnlocked.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("🌱 Plants Unlocked", fontWeight = FontWeight.Bold)
                    result.plantsUnlocked.forEach { p ->
                        Text("• $p")
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Eco tip (FR4.5 requirement)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFE8F5E9)
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("🌿 Eco Tip", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(result.ecoTip)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (result.accepted) "Back to Home" else "Try Again")
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold)
        }
    }
}

fun reasonText(reason: String?): String = when (reason) {
    "car_speed" -> "Speed too high — looks like a vehicle, not a walk."
    "zero_steps" -> "No steps recorded. Make sure the step counter is active."
    "too_short" -> "Activity too short (minimum 100 m and 60 s)."
    "duplicate" -> "You already submitted this activity recently."
    "daily_cap" -> "Daily limit reached (max 3 rewarded activities/day)."
    "unknown_stop" -> "QR code not recognised as a shuttle stop."
    "not_near_stop" -> "You need to be near the shuttle stop to check in."
    else -> "Activity could not be verified."
}
