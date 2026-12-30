package com.umbloom.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.data.commute.CommuteAdvice
import com.umbloom.app.data.garden.GardenData
import com.umbloom.app.data.garden.OwnedPlant
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.stats.UserStats
import com.umbloom.app.ui.components.drawLandscape
import com.umbloom.app.ui.components.rememberDaylight
import com.umbloom.app.domain.Spot
import com.umbloom.app.domain.GardenPlants
import com.umbloom.app.domain.Level
import com.umbloom.app.domain.Levels
import com.umbloom.app.domain.nextStepGoal
import com.umbloom.app.domain.todaysMissions
import com.umbloom.app.ui.theme.UMbloomTheme
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.garden.GardenUiState
import com.umbloom.app.ui.garden.GardenViewModel
import com.umbloom.app.ui.garden.GardenLawn
import com.umbloom.app.ui.mission.MissionViewModel
import java.util.Locale

// Fixed game colours so the HUD looks the same in light and dark mode
private val Ink = Color(0xFF1B3D1F)
private val Leaf = Color(0xFF2C6E49)
private val Gold = Color(0xFFD9B871)
private val Track = Color(0xFFDDE7DC)
private val DialogBg = Color(0xFFF6FBF4)

@Composable
fun HomeScreen(
    sessionViewModel: SessionViewModel,
    missionViewModel: MissionViewModel,
    onOpenMissions: () -> Unit = {},
    onOpenMission: (String) -> Unit = {},
    reloadKey: Int = 0, // changes when new steps were saved
    stepsOff: Boolean = false, // the user has not allowed step counting yet
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory()),
    commuteViewModel: CommuteViewModel = viewModel(factory = CommuteViewModel.Factory),
    gardenViewModel: GardenViewModel = viewModel(factory = GardenViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    val sessionState by sessionViewModel.uiState.collectAsState()
    val missionState by missionViewModel.uiState.collectAsState()
    val commuteState by commuteViewModel.state.collectAsState()
    val gardenState by gardenViewModel.state.collectAsState()
    var popup by rememberSaveable { mutableStateOf<HomePopupKind?>(null) }

    LaunchedEffect(reloadKey) {
        viewModel.load()
        gardenViewModel.load()
        missionViewModel.loadMissions()
        commuteViewModel.refresh()
    }

    HomeContent(
        state = state,
        garden = gardenState,
        missionsLeft = todaysMissions(missionState.missions, missionState.userMissions)
            .count { missionState.userMissions[it.id]?.status != MissionStatus.COMPLETED },
        advice = (commuteState as? CommuteUiState.Ready)?.advice,
        stepsOff = stepsOff,
        onRetry = viewModel::load,
        onBrowseMissions = onOpenMissions,
        onOpenPopup = { popup = it },
        onReloadGarden = gardenViewModel::load,
        onMovePlant = gardenViewModel::move,
        onWaterPlant = gardenViewModel::water
    )

    when (popup) {
        HomePopupKind.PLANTS -> PlantsPopup(
            state = gardenState,
            onAdd = gardenViewModel::add,
            onRetry = gardenViewModel::load,
            onDismiss = { popup = null }
        )
        HomePopupKind.MISSIONS -> TodaysMissionsPopup(
            state = missionState,
            onOpenMission = { popup = null; onOpenMission(it) },
            onSeeAll = { popup = null; onOpenMissions() },
            onRetry = { missionViewModel.loadMissions() },
            onDismiss = { popup = null }
        )
        HomePopupKind.CLASS -> CommutePopup(
            state = commuteState,
            onClassTimeChosen = commuteViewModel::setClassTime,
            onRetry = commuteViewModel::refresh,
            onDismiss = { popup = null }
        )
        null -> Unit
    }

    // Waits for the statistics, so the pop-up never shows a wrong level first
    val stats = (state as? HomeUiState.Success)?.stats
    if (!sessionState.hasSeenIntro && stats != null) {
        WelcomeGardenDialog(
            userName = sessionState.userName.ifBlank { "Friend" },
            totalXp = stats.totalXp,
            onDismiss = { sessionViewModel.finishIntro() }
        )
    }
}

@Composable
internal fun WelcomeGardenDialog(
    userName: String,
    totalXp: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 10.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 頂部天空 + 草地小橫幅，呼應 GardenScene
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val daylight = rememberDaylight()
                    Canvas(Modifier.fillMaxSize()) {
                        drawLandscape(ground = 0.62f, daylight = daylight)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 22.dp)
                            .size(56.dp)
                            .background(Gold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Lv.${Levels.forXp(totalXp).number}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink
                        )
                    }
                }

                Spacer(Modifier.height(30.dp))

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (totalXp > 0) "Welcome back, $userName!" else "Welcome, $userName!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (totalXp > 0) "You have $totalXp XP. Finish missions to earn more and unlock new plants."
                            else "Your garden is empty right now. Finish missions to earn XP and grow plants.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Ink.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Track) {
                            Text(
                                text = "🌱 Garden",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = Track) {
                            Text(
                                text = "✨ XP rewards",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Leaf,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Start Growing", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

/** The windows that the buttons on Home open. */
enum class HomePopupKind { PLANTS, MISSIONS, CLASS }

@Composable
fun HomeContent(
    state: HomeUiState,
    garden: GardenUiState = GardenUiState(),
    missionsLeft: Int = 0,
    advice: CommuteAdvice? = null,
    stepsOff: Boolean = false,
    onRetry: () -> Unit = {},
    onBrowseMissions: () -> Unit = {},
    onOpenPopup: (HomePopupKind) -> Unit = {},
    onReloadGarden: () -> Unit = {},
    onMovePlant: (String, Spot?) -> Unit = { _, _ -> },
    onWaterPlant: (String) -> Unit = {}
) {
    when (state) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator()
        }
        is HomeUiState.Error -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.message)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Try again") }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onBrowseMissions) { Text("Browse missions") }
        }
        is HomeUiState.Success -> Box(Modifier.fillMaxSize()) {
            GardenLawn(garden, onMove = onMovePlant, onWater = onWaterPlant)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LevelCard(state.stats, Levels.forXp(state.stats.totalXp))
                state.stats.stepsToday?.let { StepsBar(it, stepsOff, onBrowseMissions) }
                HomeButtons(missionsLeft, advice, onOpenPopup)
                if (garden.error != null) GardenError(garden.error, onReloadGarden)
            }
            if (garden.data != null && garden.data.owned.none { it.spot != null }) {
                Text(
                    "Your garden is empty. Tap Plants to add one.",
                    Modifier.align(BiasAlignment(0f, 0.4f)).padding(24.dp),
                    color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun GardenError(message: String, onRetry: () -> Unit) {
    Panel {
        Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) { Text("Reload") }
        }
    }
}

// ---------------------------------------------------------------- HUD

@Composable
private fun LevelCard(stats: UserStats, level: Level) {
    val next = Levels.nextAfter(level)
    Panel(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(48.dp).background(Gold, CircleShape), contentAlignment = Alignment.Center) {
                Text("${level.number}", style = MaterialTheme.typography.headlineMedium, color = Ink)
            }
            Column(Modifier.weight(1f)) {
                Text(level.title, style = MaterialTheme.typography.titleLarge, color = Ink)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { Levels.progressToNext(stats.totalXp) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = Leaf,
                    trackColor = Track
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (next != null) "${stats.totalXp} XP · ${next.minXp - stats.totalXp} to ${next.title}"
                    else "${stats.totalXp} XP · top level!",
                    fontSize = 11.sp, lineHeight = 15.sp,
                    color = Ink
                )
                Text(
                    "${"%.1f".format(stats.co2AvoidedKg)} kg CO₂ avoided · ${stats.verifiedActivities} verified",
                    fontSize = 11.sp, lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold, color = Leaf
                )
            }
        }
    }
}

/** Today's steps and the next goal. Opens Missions, where step counting can be turned on. */
@Composable
private fun StepsBar(steps: Int, stepsOff: Boolean, onClick: () -> Unit) {
    val goal = nextStepGoal(steps)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 4.dp
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("👟", fontSize = 20.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        String.format(Locale.US, "%,d steps today", steps),
                        Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink
                    )
                    Text(
                        when {
                            stepsOff -> "Turn on counting"
                            goal != null -> String.format(Locale.US, "Goal %,d", goal)
                            else -> "All goals reached"
                        },
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Leaf
                    )
                }
                LinearProgressIndicator(
                    progress = { if (goal == null) 1f else steps.toFloat() / goal },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = Leaf,
                    trackColor = Track
                )
            }
        }
    }
}

@Composable
private fun HomeButtons(missionsLeft: Int, advice: CommuteAdvice?, onOpenPopup: (HomePopupKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeButton(Icons.Default.LocalFlorist, "Plants", { onOpenPopup(HomePopupKind.PLANTS) }, Modifier.weight(1f))
        HomeButton(
            Icons.Default.Checklist, "Missions", { onOpenPopup(HomePopupKind.MISSIONS) },
            Modifier.weight(1f), count = missionsLeft
        )
        // Shows the suggestion itself, so it is seen without opening the pop-up
        HomeButton(
            icon = when (advice?.takeShuttle) {
                true -> Icons.Default.Umbrella
                false -> Icons.Default.WbSunny
                null -> Icons.Default.WbCloudy
            },
            label = when (advice?.takeShuttle) {
                true -> "Take bus"
                false -> "Walk"
                null -> "Weather"
            },
            onClick = { onOpenPopup(HomePopupKind.CLASS) },
            modifier = Modifier.weight(1f),
            highlighted = advice != null
        )
    }
}

/** Small button above the garden. [count] shows how many missions are left today. */
@Composable
private fun HomeButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int = 0,
    highlighted: Boolean = false
) {
    Box(modifier) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = CircleShape,
            color = if (highlighted) Leaf else Color.White.copy(alpha = 0.94f),
            shadowElevation = 4.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    icon, contentDescription = null, Modifier.size(18.dp),
                    tint = if (highlighted) Color.White else Leaf
                )
                Text(
                    label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = if (highlighted) Color.White else Ink, maxLines = 1
                )
            }
        }
        if (count > 0) {
            Badge(
                Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = (-4).dp),
                containerColor = Gold, contentColor = Ink
            ) {
                Text("$count", Modifier.semantics { contentDescription = "$count left today" })
            }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
        content = content
    )
}

// ---------------------------------------------------------------- previews

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun HomePreview() {
    val data = GardenData(
        plants = emptyList(),
        owned = GardenPlants.unlockedAt(3).mapIndexed { i, plant ->
            OwnedPlant(plant.code, x = (plant.col + 0.5f) / 4, y = (plant.row + 0.5f) / 5, waterCount = i % 6)
        },
        badges = emptyList(),
        earnedBadges = emptySet()
    )
    UMbloomTheme {
        HomeContent(HomeUiState.Success(UserStats(430, 3.4, 12)), garden = GardenUiState(data), missionsLeft = 2)
    }
}
