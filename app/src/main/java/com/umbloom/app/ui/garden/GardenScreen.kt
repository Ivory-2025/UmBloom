package com.umbloom.app.ui.garden

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.garden.GardenData
import com.umbloom.app.data.garden.GardenRepository
import com.umbloom.app.data.remote.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun GardenScreen() {
    val repository = remember { GardenRepository() }
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<GardenData?>(null) }
    var positions by remember { mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        error = null
        try {
            val loaded = repository.load()
            positions = loaded.owned.mapNotNull { plant ->
                val x = plant.x
                val y = plant.y
                if (x != null && y != null) plant.code to (x to y) else null
            }.toMap()
            data = loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.userMessage("Could not load your garden.")
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("My Garden", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary)
        val loaded = data
        if (loaded == null) {
            if (error == null) CircularProgressIndicator()
            else {
                Text(error ?: "Garden unavailable.")
                Button(onClick = { attempt++ }) { Text("Retry") }
            }
        } else {
            Text("Choose a plant, then tap a grid cell.")
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selected == null, onClick = { selected = null },
                    label = { Text("Remove") })
                loaded.owned.forEach { owned ->
                    val name = loaded.plants.find { it.code == owned.code }?.name ?: owned.code
                    FilterChip(selected = selected == owned.code,
                        onClick = { selected = owned.code }, label = { Text(name) })
                }
            }
            if (loaded.owned.isEmpty()) Text("Earn XP to unlock plants.")
            repeat(5) { y ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { x ->
                        val code = positions.entries.find { it.value == (x to y) }?.key
                        val name = loaded.plants.find { it.code == code }?.name ?: "Empty"
                        Box(
                            Modifier.weight(1f).height(64.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                                .clickable(enabled = !saving) {
                                    val cell = x to y
                                    val updated = positions.filterValues { it != cell }.toMutableMap()
                                    selected?.let { updated[it] = cell }
                                    positions = updated
                                    message = null
                                }.padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(name, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            Button(enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
                saving = true
                error = null
                scope.launch {
                    try {
                        repository.save(positions)
                        message = "Garden saved"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.userMessage("Could not save your garden.")
                    } finally { saving = false }
                }
            }) { Text(if (saving) "Saving…" else "Save Garden") }
            message?.let { Text(it) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            HorizontalDivider()
            Text("Badges", style = MaterialTheme.typography.titleLarge)
            if (loaded.badges.isEmpty()) Text("No badges earned yet.")
            loaded.badges.forEach { badge ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(badge.name, style = MaterialTheme.typography.titleMedium)
                        Text(badge.description)
                    }
                }
            }
        }
    }
}
