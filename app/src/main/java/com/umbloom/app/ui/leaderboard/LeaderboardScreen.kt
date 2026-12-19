package com.umbloom.app.ui.leaderboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.data.leaderboard.FakeLeaderboardRepository
import com.umbloom.app.data.leaderboard.LeaderboardEntry
import com.umbloom.app.domain.Levels
import com.umbloom.app.ui.theme.UMbloomTheme

// Same fixed game colours as the Home screen
private val Ink = Color(0xFF1B3D1F)
private val Leaf = Color(0xFF43A047)
private val Gold = Color(0xFFFFB300)
private val Silver = Color(0xFF9E9E9E)
private val Bronze = Color(0xFFB87333)

private fun tierColor(level: Int): Color = when (level) {
    1 -> Color(0xFF9CCC65)
    2 -> Color(0xFF66BB6A)
    3 -> Color(0xFF26A69A)
    4 -> Color(0xFF42A5F5)
    else -> Color(0xFFAB47BC)
}

private fun tierEmoji(level: Int): String = when (level) {
    1 -> "🌱"
    2 -> "🌿"
    3 -> "🌳"
    4 -> "🌲"
    else -> "🏆"
}

private fun levelTitle(level: Int): String =
    Levels.all.firstOrNull { it.number == level }?.title ?: "Seedling"

@Composable
fun LeaderboardScreen(
    viewModel: LeaderboardViewModel = viewModel(factory = LeaderboardViewModel.factory())
) {
    val state by viewModel.state.collectAsState()
    LeaderboardContent(state = state, onRetry = viewModel::load)
}

@Composable
fun LeaderboardContent(state: LeaderboardUiState, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        SkyBackground()
        when (state) {
            LeaderboardUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is LeaderboardUiState.Error -> Surface(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.92f)
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("😕", fontSize = 36.sp)
                    Text(state.message, color = Ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry) { Text("Try again") }
                }
            }
            is LeaderboardUiState.Success -> Board(state.entries)
        }
    }
}

// ---------------------------------------------------------------- scene

@Composable
private fun SkyBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF6EC1F2), Color(0xFFCDEEFF)), endY = h * 0.5f),
            size = Size(w, h * 0.5f)
        )
        drawCircle(Color(0xFFFFE082), radius = w * 0.10f, center = Offset(w * 0.86f, h * 0.10f))
        val farHill = Path().apply {
            moveTo(0f, h * 0.42f)
            quadraticBezierTo(w * 0.25f, h * 0.28f, w * 0.55f, h * 0.38f)
            quadraticBezierTo(w * 0.80f, h * 0.45f, w, h * 0.34f)
            lineTo(w, h * 0.46f)
            lineTo(0f, h * 0.46f)
            close()
        }
        drawPath(farHill, Color(0xFFA5D6A7))
        val nearHill = Path().apply {
            moveTo(0f, h * 0.44f)
            quadraticBezierTo(w * 0.35f, h * 0.36f, w * 0.70f, h * 0.43f)
            quadraticBezierTo(w * 0.90f, h * 0.47f, w, h * 0.41f)
            lineTo(w, h * 0.48f)
            lineTo(0f, h * 0.48f)
            close()
        }
        drawPath(nearHill, Color(0xFF81C784))
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF81C784), Color(0xFF2E7D32)),
                startY = h * 0.44f,
                endY = h
            ),
            topLeft = Offset(0f, h * 0.44f),
            size = Size(w, h * 0.56f)
        )
    }
}

// ---------------------------------------------------------------- board

@Composable
private fun Board(entries: List<LeaderboardEntry>) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val grow by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "podiumGrow"
    )

    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.92f)) {
                Text(
                    "No players yet.\nComplete a mission to be the first! 🌱",
                    modifier = Modifier.padding(20.dp),
                    color = Ink,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val top = entries.take(3)
    val rest = entries.drop(3)
    val me = entries.firstOrNull { it.isMe }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header()
            Podium(top, grow)
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color(0xFFF4FBF3)
            ) {
                if (rest.isEmpty()) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text("More players will appear as they join 🌱", color = Ink, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(rest) { index, entry -> EntryRow(entry, index, started) }
                    }
                }
            }
        }
        if (me != null) {
            MyRankBar(me, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
}

@Composable
private fun Header() {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
        Text("🏆 Leaderboard", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip("Individual", selected = true)
            // Faculty and college rankings unlock once the core loop works.
            ModeChip("🔒 Faculty", selected = false)
            ModeChip("🔒 College", selected = false)
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean) {
    Box(
        Modifier
            .background(if (selected) Gold else Color.White.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Ink else Ink.copy(alpha = 0.6f)
        )
    }
}

// ---------------------------------------------------------------- podium

@Composable
private fun Podium(top: List<LeaderboardEntry>, grow: Float) {
    // Visual order: 2nd, 1st, 3rd
    val slots = listOf(top.getOrNull(1), top.getOrNull(0), top.getOrNull(2))
    val blockHeights = listOf(68.dp, 90.dp, 52.dp)
    val avatarSizes = listOf(52.dp, 64.dp, 52.dp)
    val rings = listOf(Silver, Gold, Bronze)
    val faceColors = listOf(Color(0xFFE0E0E0), Color(0xFFFFE082), Color(0xFFE0A872))

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        slots.forEachIndexed { i, entry ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (entry != null) {
                    if (i == 1) Crown()
                    Avatar(entry.nickname, avatarSizes[i], rings[i])
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (entry.isMe) "${entry.nickname} (you)" else entry.nickname,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LevelPill(entry.level)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(blockHeights[i] * grow)
                            .background(
                                Brush.verticalGradient(listOf(faceColors[i], rings[i])),
                                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${entry.rank}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.graphicsLayer { alpha = grow }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Crown() {
    val transition = rememberInfiniteTransition(label = "crown")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crownBob"
    )
    Text("👑", fontSize = 26.sp, modifier = Modifier.graphicsLayer { translationY = bob })
}

// ---------------------------------------------------------------- list rows

@Composable
private fun EntryRow(entry: LeaderboardEntry, index: Int, started: Boolean) {
    val appear by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(350, delayMillis = index.coerceAtMost(8) * 50),
        label = "rowAppear"
    )
    Surface(
        modifier = Modifier.graphicsLayer {
            alpha = appear
            translationY = (1f - appear) * 40f
        },
        shape = RoundedCornerShape(16.dp),
        color = if (entry.isMe) Color(0xFFFFF3C4) else Color.White,
        shadowElevation = 3.dp,
        border = if (entry.isMe) BorderStroke(2.dp, Gold) else null
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(34.dp).background(if (entry.isMe) Gold else Color(0xFFE3F2E1), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("${entry.rank}", fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp)
            }
            Avatar(entry.nickname, 44.dp, tierColor(entry.level))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        entry.nickname,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isMe) {
                        Box(Modifier.background(Gold, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                            Text("YOU", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                        }
                    }
                }
                Text(
                    entry.faculty ?: "",
                    fontSize = 12.sp,
                    color = Ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LevelPill(entry.level)
        }
    }
}

@Composable
private fun MyRankBar(me: LeaderboardEntry, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(22.dp), color = Ink, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("#${me.rank}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
            Avatar(me.nickname, 40.dp, Gold)
            Column(Modifier.weight(1f)) {
                Text("You · ${me.nickname}", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(levelTitle(me.level), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
            LevelPill(me.level, textColor = Color.White)
        }
    }
}

// ---------------------------------------------------------------- small parts

@Composable
private fun Avatar(name: String, size: Dp, ring: Color) {
    val palette = listOf(0xFF26A69A, 0xFF5C6BC0, 0xFFEF6C00, 0xFFAD1457, 0xFF00897B, 0xFF6D4C41, 0xFF3949AB, 0xFF7CB342)
    val background = Color(palette[(name.hashCode() and 0x7fffffff) % palette.size])
    Box(
        Modifier
            .size(size)
            .border(3.dp, ring, CircleShape)
            .padding(3.dp)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.4f).sp
        )
    }
}

@Composable
private fun LevelPill(level: Int, textColor: Color = Ink) {
    Box(
        Modifier
            .background(tierColor(level).copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text("${tierEmoji(level)} Lv $level", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor)
    }
}

// ---------------------------------------------------------------- previews

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun LeaderboardPreview() {
    UMbloomTheme(dynamicColor = false) {
        LeaderboardContent(
            LeaderboardUiState.Success(FakeLeaderboardRepository.fakeEntries),
            onRetry = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun LeaderboardFewPlayersPreview() {
    UMbloomTheme(dynamicColor = false) {
        LeaderboardContent(
            LeaderboardUiState.Success(FakeLeaderboardRepository.fakeEntries.take(4)),
            onRetry = {}
        )
    }
}
