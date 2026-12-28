package com.umbloom.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.garden.PlantInfo
import com.umbloom.app.domain.GardenPlants
import com.umbloom.app.ui.garden.GardenUiState
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.MutedSlate
import java.util.Locale

/** Every plant: the ones to add, the ones in the garden, and the level that unlocks the rest. */
@Composable
fun PlantsPopup(state: GardenUiState, onAdd: (String) -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    HomePopup("Plants", onDismiss) {
        val data = state.data
        if (data == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.error ?: "Loading your plants…",
                    Modifier.weight(1f), fontSize = 13.sp, color = MutedSlate
                )
                if (state.error != null) {
                    TextButton(onClick = onRetry) { Text("Try again", color = BotanicalGreen) }
                }
            }
            return@HomePopup
        }
        Text(
            if (data.owned.isEmpty()) "Finish an activity to get your first plants."
            else "Drag a plant in the garden to move it. Tap it to water it.",
            fontSize = 13.sp, color = MutedSlate
        )
        val owned = data.owned.associateBy { it.code }
        val order = compareBy<PlantInfo>(
            { it.code !in owned }, { owned[it.code]?.spot != null },
            { it.requiredSteps ?: 0 }, { it.requiredLevel }
        )
        data.plants.sortedWith(order).forEach { plant ->
            val mine = owned[plant.code]
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    GardenPlants.demo.find { it.code == plant.code }?.emoji ?: "🌱",
                    Modifier.alpha(if (mine != null) 1f else 0.35f), fontSize = 24.sp
                )
                Text(
                    plant.name, Modifier.weight(1f),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    color = if (mine != null) CharcoalText else MutedSlate
                )
                when {
                    mine == null -> Text(
                        plant.requiredSteps?.let { String.format(Locale.US, "%,d steps in a day", it) }
                            ?: "Level ${plant.requiredLevel}",
                        fontSize = 12.sp, color = MutedSlate
                    )
                    mine.spot != null -> Text("In the garden", fontSize = 12.sp, color = MutedSlate)
                    else -> TextButton(onClick = { onAdd(plant.code) }) { Text("Add", color = BotanicalGreen) }
                }
            }
        }
    }
}
