package com.umbloom.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.domain.XpEntry
import com.umbloom.app.domain.XpHistory
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.WarmCreamBg
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val malaysia: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

/** Every trip and mission that gave XP, newest first. Opened from the level card on Profile. */
@Composable
fun XpHistoryScreen(
    onBack: () -> Unit,
    viewModel: XpHistoryViewModel = viewModel(factory = XpHistoryViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }
    XpHistoryContent(state, onBack = onBack, onRetry = viewModel::load)
}

@Composable
internal fun XpHistoryContent(
    state: XpHistoryUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    today: LocalDate = LocalDate.now(malaysia)
) {
    Column(Modifier.fillMaxSize().background(WarmCreamBg)) {
        Row(Modifier.padding(start = 4.dp, top = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BotanicalGreenDark)
            }
            Text("XP history", style = MaterialTheme.typography.headlineSmall, color = BotanicalGreenDark)
        }
        when (state) {
            XpHistoryUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = BotanicalGreen)
            }
            is XpHistoryUiState.Error -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(state.message, textAlign = TextAlign.Center)
                Button(onClick = onRetry) { Text("Try again") }
            }
            is XpHistoryUiState.Ready -> HistoryList(state.history, today)
        }
    }
}

@Composable
private fun HistoryList(history: XpHistory, today: LocalDate) {
    val days = remember(history) { history.entries.groupBy { it.at.atZone(malaysia).toLocalDate() }.toList() }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("${history.totalXp} XP in total", fontWeight = FontWeight.SemiBold, color = MutedSlate)
        }
        if (days.isEmpty()) item {
            Text(
                "Nothing here yet. Walk, cycle, check in at a shuttle stop or finish a mission to earn XP.",
                Modifier.padding(vertical = 16.dp), color = MutedSlate
            )
        }
        days.forEach { (day, entries) ->
            item {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(
                        when (day) {
                            today -> "Today"
                            today.minusDays(1) -> "Yesterday"
                            else -> dayFormat.format(day)
                        },
                        Modifier.weight(1f), fontWeight = FontWeight.Bold, color = BotanicalGreenDark
                    )
                    Text("+${entries.sumOf { it.xp }} XP", fontWeight = FontWeight.Bold, color = MutedSlate)
                }
            }
            items(entries) { EntryRow(it) }
        }
        if (history.otherXp > 0) item {
            HistoryRow("⭐", "Other XP", "Older XP that is not in this list", history.otherXp)
        }
    }
}

@Composable
private fun EntryRow(entry: XpEntry) {
    val icon = when {
        entry.isMission -> "🏅"
        entry.title == "Bicycle ride" -> "🚲"
        entry.title.startsWith("Shuttle") -> "🚌"
        else -> "🚶"
    }
    val time = timeFormat.format(entry.at.atZone(malaysia))
    HistoryRow(icon, entry.title, listOfNotNull(time, entry.detail).joinToString(" · "), entry.xp)
}

@Composable
private fun HistoryRow(icon: String, title: String, detail: String, xp: Int) {
    Surface(shape = MaterialTheme.shapes.medium, color = Color.White, shadowElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(icon, fontSize = 22.sp)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = CharcoalText)
                Text(detail, fontSize = 12.sp, color = MutedSlate)
            }
            Text("+$xp XP", fontWeight = FontWeight.Bold, color = if (xp > 0) BotanicalGreen else MutedSlate)
        }
    }
}
