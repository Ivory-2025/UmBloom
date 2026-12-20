package com.umbloom.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.data.stats.UserStats
import com.umbloom.app.domain.GardenPlant
import com.umbloom.app.domain.GardenPlants
import com.umbloom.app.domain.Level
import com.umbloom.app.domain.Levels
import com.umbloom.app.ui.theme.UMbloomTheme
import com.umbloom.app.ui.auth.SessionViewModel

// Fixed game colours so the HUD looks the same in light and dark mode
private val Ink = Color(0xFF1B3D1F)
private val Leaf = Color(0xFF43A047)
private val Gold = Color(0xFFFFB300)
private val Track = Color(0xFFDCEDC8)
private val DialogBg = Color(0xFFF6FBF4)

@Composable
fun HomeScreen(
    sessionViewModel: SessionViewModel,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory())
) {
    val state by viewModel.state.collectAsState()
    val sessionState by sessionViewModel.uiState.collectAsState()

    HomeContent(state = state, onRetry = viewModel::load)

    if (sessionState.onboardingCompleted && !sessionState.hasSeenIntro) {
        WelcomeGardenDialog(
            userName = sessionState.userName.ifBlank { "Friend" },
            level = sessionState.level,
            onDismiss = {
                sessionViewModel.finishIntro()
            }
        )
    }
}

@Composable
private fun WelcomeGardenDialog(
    userName: String,
    level: Int,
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
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF7EC8F5), Color(0xFFE3F6FF)),
                                endY = size.height * 0.68f
                            ),
                            size = Size(size.width, size.height * 0.68f)
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF81C784), Color(0xFF43A047)),
                                startY = size.height * 0.62f,
                                endY = size.height
                            ),
                            topLeft = Offset(0f, size.height * 0.62f),
                            size = Size(size.width, size.height * 0.38f)
                        )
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
                            text = "Lv.$level",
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
                        text = "Welcome, $userName!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Your garden is empty right now. Finish missions to earn XP and grow plants.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Ink.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Track) {
                            Text(
                                text = "🌱 0 Plants",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = Track) {
                            Text(
                                text = "✨ 0 XP",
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

@Composable
fun HomeContent(state: HomeUiState, onRetry: () -> Unit) {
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
        }
        is HomeUiState.Success -> GardenHome(state.stats)
    }
}

@Composable
private fun GardenHome(stats: UserStats) {
    val level = Levels.forXp(stats.totalXp)
    Box(Modifier.fillMaxSize()) {
        GardenScene(GardenPlants.unlockedAt(level.number))
        Hud(stats, level)
    }
}

// ---------------------------------------------------------------- garden

@Composable
private fun GardenScene(plants: List<GardenPlant>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val groundTop = h * 0.40f
        val gardenHeight = (h - groundTop) - 28.dp

        Canvas(Modifier.fillMaxSize()) {
            // sky
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF7EC8F5), Color(0xFFE3F6FF)), endY = size.height * 0.45f),
                size = Size(size.width, size.height * 0.45f)
            )
            // sun
            drawCircle(Color(0xFFFFE082), radius = size.width * 0.09f, center = Offset(size.width * 0.82f, size.height * 0.30f))
            // distant hills
            val hills = Path().apply {
                moveTo(0f, size.height * 0.44f)
                quadraticBezierTo(size.width * 0.25f, size.height * 0.31f, size.width * 0.5f, size.height * 0.40f)
                quadraticBezierTo(size.width * 0.75f, size.height * 0.48f, size.width, size.height * 0.36f)
                lineTo(size.width, size.height * 0.46f)
                lineTo(0f, size.height * 0.46f)
                close()
            }
            drawPath(hills, Color(0xFFA5D6A7))
            // grass
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF81C784), Color(0xFF2E7D32)),
                    startY = size.height * 0.40f,
                    endY = size.height
                ),
                topLeft = Offset(0f, size.height * 0.40f),
                size = Size(size.width, size.height * 0.60f)
            )
        }

        Text("☁️", fontSize = 38.sp, modifier = Modifier.offset(x = w * 0.10f, y = h * 0.30f))
        Text("☁️", fontSize = 28.sp, modifier = Modifier.offset(x = w * 0.55f, y = h * 0.27f))

        // back rows first so front plants overlap them
        plants.sortedBy { it.row }.forEach { plant ->
            val rowScale = 0.65f + 0.35f * (plant.row / (GardenPlants.ROWS - 1f))
            val size = 56.dp * rowScale * plant.scale
            val cx = w * ((plant.col + 0.5f) / GardenPlants.COLS)
            val cy = groundTop + gardenHeight * ((plant.row + 0.5f) / GardenPlants.ROWS)
            PlantSprite(plant.emoji, size, Modifier.offset(cx - size / 2, cy - size / 2))
        }
    }
}

@Composable
private fun PlantSprite(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(size * 0.8f)
                .height(size * 0.22f)
                .background(Color.Black.copy(alpha = 0.14f), CircleShape)
        )
        Text(emoji, fontSize = (size.value * 0.75f).sp)
    }
}

// ---------------------------------------------------------------- HUD

private data class HomeMission(val emoji: String, val title: String, val reward: String, val progress: Float)

// Placeholder until the mission list is connected
private val demoMissions = listOf(
    HomeMission("🚶", "Walking Warrior", "+30 XP", 0.4f),
    HomeMission("🚌", "Green Commuter", "+25 XP", 0f)
)

@Composable
private fun Hud(stats: UserStats, level: Level) {
    val next = Levels.nextAfter(level)
    Column(
        Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // level + XP
        Panel(Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(48.dp).background(Gold, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${level.number}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(level.title, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { Levels.progressToNext(stats.totalXp) },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = Leaf,
                        trackColor = Track
                    )
                    Text(
                        if (next != null) "${stats.totalXp} XP · ${next.minXp - stats.totalXp} to ${next.title}"
                        else "${stats.totalXp} XP · top level!",
                        fontSize = 11.sp,
                        color = Ink
                    )
                }
            }
        }

        // stat chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("🌍", "${"%.1f".format(stats.co2AvoidedKg)} kg CO₂")
            StatChip("✅", "${stats.verifiedActivities} verified")
        }

        // missions
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            demoMissions.forEach { mission ->
                Panel(Modifier.weight(1f)) { MissionCard(mission) }
            }
        }
    }
}

@Composable
private fun MissionCard(mission: HomeMission) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(mission.emoji, fontSize = 18.sp)
            Text(
                mission.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LinearProgressIndicator(
            progress = { mission.progress },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = Gold,
            trackColor = Track
        )
        Text(mission.reward, fontSize = 11.sp, color = Ink)
    }
}

@Composable
private fun StatChip(icon: String, text: String) {
    Panel {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(icon, fontSize = 14.sp)
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.88f),
        shadowElevation = 4.dp,
        content = content
    )
}

// ---------------------------------------------------------------- previews

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun HomePreviewLevel2() {
    UMbloomTheme(dynamicColor = false) {
        HomeContent(HomeUiState.Success(UserStats(130, 1.8, 4)), onRetry = {})
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun HomePreviewLevel5() {
    UMbloomTheme(dynamicColor = false) {
        HomeContent(HomeUiState.Success(UserStats(1200, 14.2, 40)), onRetry = {})
    }
}
