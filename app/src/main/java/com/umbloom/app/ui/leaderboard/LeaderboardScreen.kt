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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.umbloom.app.data.leaderboard.GroupEntry
import com.umbloom.app.data.leaderboard.LeaderboardEntry
import com.umbloom.app.domain.Levels
import com.umbloom.app.ui.auth.CollegeOptions
import com.umbloom.app.ui.auth.FacultyOptions
import com.umbloom.app.ui.components.drawLandscape
import com.umbloom.app.ui.theme.UMbloomTheme

// Same fixed game colours as the Home screen
private val Ink = Color(0xFF12332A)
private val Leaf = Color(0xFF2C6E49)
private val Gold = Color(0xFFD9B871)
private val Silver = Color(0xFFA9B0AC)
private val Bronze = Color(0xFFA8794F)

private fun tierColor(level: Int): Color = when (level) {
    1 -> Color(0xFF9DB58A)
    2 -> Color(0xFF6E9E78)
    3 -> Color(0xFF3F7F6E)
    4 -> Color(0xFF4F7396)
    else -> Color(0xFF7A3B4C)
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

enum class BoardMode(val label: String, val kind: String) {
    INDIVIDUAL("Individual", ""),
    FACULTY("Faculty", "faculty"),
    COLLEGE("College", "college")
}

@Composable
fun LeaderboardScreen(
    viewModel: LeaderboardViewModel = viewModel(factory = LeaderboardViewModel.factory())
) {
    val state by viewModel.state.collectAsState()
    val groups by viewModel.groups.collectAsState()
    var mode by rememberSaveable { mutableStateOf(BoardMode.INDIVIDUAL) }
    LaunchedEffect(mode) {
        if (mode == BoardMode.INDIVIDUAL) viewModel.load() else viewModel.loadGroups()
    }
    if (mode == BoardMode.INDIVIDUAL) {
        LeaderboardContent(state = state, onRetry = viewModel::load, onMode = { mode = it })
    } else {
        GroupContent(mode, groups, onRetry = viewModel::loadGroups, onMode = { mode = it })
    }
}

@Composable
fun LeaderboardContent(state: LeaderboardUiState, onRetry: () -> Unit, onMode: (BoardMode) -> Unit = {}) {
    Box(Modifier.fillMaxSize()) {
        SkyBackground()
        when (state) {
            LeaderboardUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is LeaderboardUiState.Error ->
                ErrorCard(state.message, onRetry, Modifier.align(Alignment.Center))
            is LeaderboardUiState.Success -> Board(state.entries, onMode)
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.padding(24.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.92f)
    ) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("😕", fontSize = 36.sp)
            Text(message, color = Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Try again") }
        }
    }
}

// ---------------------------------------------------------------- faculty and college

@Composable
fun GroupContent(
    mode: BoardMode,
    state: GroupsUiState,
    onRetry: () -> Unit,
    onMode: (BoardMode) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        SkyBackground()
        Column(Modifier.fillMaxSize()) {
            Header(mode, onMode)
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color(0xFFF6F5EF)
            ) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    when (state) {
                        GroupsUiState.Loading -> CircularProgressIndicator()
                        is GroupsUiState.Error -> ErrorCard(state.message, onRetry)
                        is GroupsUiState.Success -> GroupList(state.groups.filter { it.kind == mode.kind })
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupList(groups: List<GroupEntry>) {
    if (groups.isEmpty()) {
        Text("No players yet 🌱", color = Ink)
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(groups) { GroupRow(it) }
    }
}

private fun groupName(group: GroupEntry): String =
    if (group.kind == BoardMode.FACULTY.kind) FacultyOptions.find { it.code == group.code }?.name ?: group.code
    else CollegeOptions.find { it.code == group.code }?.name ?: group.code

@Composable
private fun GroupRow(group: GroupEntry) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (group.isMine) Color(0xFFFAF3E2) else Color.White,
        shadowElevation = 1.dp,
        border = if (group.isMine) BorderStroke(1.5.dp, Gold) else null
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(34.dp).background(if (group.isMine) Gold else Color(0xFFE9F0EA), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("${group.rank}", fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(groupName(group), fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp)
                Text(
                    (if (group.members == 1) "1 student" else "${group.members} students") +
                        if (group.isMine) " · yours" else "",
                    fontSize = 12.sp,
                    color = Ink.copy(alpha = 0.7f)
                )
            }
            Text(
                group.totalXp?.let { "$it XP" } ?: "XP shows from\n3 students",
                fontSize = if (group.totalXp != null) 14.sp else 11.sp,
                fontWeight = if (group.totalXp != null) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.End,
                color = Ink
            )
        }
    }
}

// ---------------------------------------------------------------- scene

@Composable
private fun SkyBackground() {
    Canvas(Modifier.fillMaxSize()) { drawLandscape(ground = 0.44f) }
}

// ---------------------------------------------------------------- board

@Composable
private fun Board(entries: List<LeaderboardEntry>, onMode: (BoardMode) -> Unit) {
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
            Header(BoardMode.INDIVIDUAL, onMode)
            Podium(top, grow)
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color(0xFFF6F5EF)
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
private fun Header(mode: BoardMode, onMode: (BoardMode) -> Unit) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
        Text("Leaderboard", style = MaterialTheme.typography.headlineLarge, color = Ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoardMode.entries.forEach { ModeChip(it.label, selected = it == mode) { onMode(it) } }
        }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Gold else Color.White.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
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
    val faceColors = listOf(Color(0xFFD5DAD7), Color(0xFFEBD7A6), Color(0xFFCBA37E))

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
        color = if (entry.isMe) Color(0xFFFAF3E2) else Color.White,
        shadowElevation = 1.dp,
        border = if (entry.isMe) BorderStroke(1.5.dp, Gold) else null
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(34.dp).background(if (entry.isMe) Gold else Color(0xFFE9F0EA), CircleShape),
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
    val palette = listOf(0xFF2C6E49, 0xFF2F4B6E, 0xFFA8741A, 0xFF7A3B4C, 0xFF3F7F6E, 0xFF6B5344, 0xFF4C4F7C, 0xFF4F7A28)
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
