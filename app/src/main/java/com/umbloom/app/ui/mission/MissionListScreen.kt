package com.umbloom.app.ui.mission

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.ui.components.ErrorView
import com.umbloom.app.ui.components.LoadingView
import com.umbloom.app.ui.theme.AmberXP
import com.umbloom.app.ui.theme.AmberXpBg
import com.umbloom.app.ui.theme.AmberXpBorder
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.CompletedGreen
import com.umbloom.app.ui.theme.CompletedGreenBg
import com.umbloom.app.ui.theme.CoralRed
import com.umbloom.app.ui.theme.CoralRedBg
import com.umbloom.app.ui.theme.FrostedWhite
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMist
import com.umbloom.app.ui.theme.SageMistBorder
import com.umbloom.app.ui.theme.SageRadialTop
import com.umbloom.app.ui.theme.UMbloomTheme
import com.umbloom.app.ui.theme.WarmCreamBg

@Composable
fun MissionListScreen(
    viewModel: MissionViewModel,
    onMissionClick: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.actionMessage) {
        state.actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    MissionListContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onMissionClick = onMissionClick,
        onCategorySelected = { viewModel.setCategoryFilter(it) },
        onStartMission = { viewModel.startMission(missionId = it) },
        onRetry = { viewModel.loadMissions() }
    )
}

@Composable
fun MissionListContent(
    state: MissionUiState,
    snackbarHostState: SnackbarHostState,
    onMissionClick: (String) -> Unit,
    onCategorySelected: (MissionCategory?) -> Unit,
    onStartMission: (String) -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = WarmCreamBg
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(SageRadialTop, WarmCreamBg),
                        endY = 400f
                    )
                )
        ) {
            when {
                state.isLoading && state.missions.isEmpty() -> {
                    LoadingView(message = "Fetching Eco-Missions...")
                }

                state.errorMessage != null && state.missions.isEmpty() -> {
                    ErrorView(
                        message = state.errorMessage ?: "Error loading missions",
                        onRetry = onRetry
                    )
                }

                else -> {
                    val filteredMissions = state.missions.filter { mission ->
                        (state.selectedCategory == null || mission.category == state.selectedCategory) &&
                                (state.selectedCycle == null || mission.cycle == state.selectedCycle)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            TopHeaderUserRow()
                        }

                        item {
                            StreakBanner(streakDays = state.streakDays)
                        }

                        item {
                            FilterChipsRow(
                                selectedCategory = state.selectedCategory,
                                onCategorySelected = onCategorySelected
                            )
                        }

                        // Active Hero Mission Card
                        val activeMission = filteredMissions.firstOrNull {
                            val userM = state.userMissions[it.id]
                            userM?.status == MissionStatus.ONGOING || it.id == "m1"
                        } ?: filteredMissions.firstOrNull()

                        activeMission?.let { mission ->
                            val userMission = state.userMissions[mission.id]
                            item {
                                ActiveMissionHeroCard(
                                    mission = mission,
                                    userMission = userMission,
                                    onTrackClick = { onMissionClick(mission.id) }
                                )
                            }
                        }

                        // Daily Missions Section
                        val dailyMissions = filteredMissions.filter { it.cycle == MissionCycle.DAILY }
                        if (dailyMissions.isNotEmpty()) {
                            item {
                                SectionHeaderRow(title = "DAILY MISSIONS", onSeeAll = {})
                            }
                            items(dailyMissions, key = { it.id }) { mission ->
                                val userMission = state.userMissions[mission.id]
                                CompactMissionCard(
                                    mission = mission,
                                    userMission = userMission,
                                    onCardClick = { onMissionClick(mission.id) },
                                    onStartClick = { onStartMission(mission.id) }
                                )
                            }
                        }

                        // Weekly Challenge Section
                        val weeklyMissions = filteredMissions.filter { it.cycle == MissionCycle.WEEKLY }
                        if (weeklyMissions.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                SectionHeaderRow(title = "WEEKLY CHALLENGE", onSeeAll = null)
                            }
                            items(weeklyMissions, key = { it.id }) { mission ->
                                val userMission = state.userMissions[mission.id]
                                WeeklyChallengeCard(
                                    mission = mission,
                                    userMission = userMission,
                                    onCardClick = { onMissionClick(mission.id) },
                                    onStartClick = { onStartMission(mission.id) }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopHeaderUserRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "UMbloom",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = BotanicalGreen
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.Eco,
                contentDescription = "Sprout",
                tint = BotanicalGreen,
                modifier = Modifier.size(24.dp)
            )
        }

        // Profile pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FrostedWhite.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, HairlineBorder),
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(SageMist),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Avatar",
                        tint = BotanicalGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Level 2 • Sprout",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalText,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "730 XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun StreakBanner(streakDays: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(AmberXpBg.copy(alpha = 0.9f), SageMist.copy(alpha = 0.9f))
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = "🔥", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "$streakDays-Day Eco Streak",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalText,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "2 days until 7-day bonus • +100 XP",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            fontSize = 11.sp
                        )
                    }
                }

                SevenDotStepper(completedCount = streakDays.coerceAtMost(7))
            }
        }
    }
}

@Composable
fun SevenDotStepper(completedCount: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(7) { index ->
            val isCompleted = index < completedCount
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isCompleted) BotanicalGreen else Color.Transparent)
                    .then(
                        if (!isCompleted) Modifier.border(1.dp, MutedSlate.copy(alpha = 0.4f), CircleShape) else Modifier
                    )
            )
        }
    }
}

@Composable
fun FilterChipsRow(
    selectedCategory: MissionCategory?,
    onCategorySelected: (MissionCategory?) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChipPill(
                title = "All",
                icon = null,
                selected = selectedCategory == null,
                onClick = { onCategorySelected(null) }
            )
        }
        items(MissionCategory.entries) { category ->
            FilterChipPill(
                title = category.displayName,
                icon = category.getIcon(),
                selected = selectedCategory == category,
                onClick = { onCategorySelected(category) }
            )
        }
        item {
            FilterChipPill(
                title = "Special",
                icon = Icons.Default.Spa,
                selected = false,
                onClick = {}
            )
        }
    }
}

@Composable
fun FilterChipPill(
    title: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        leadingIcon = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        shape = RoundedCornerShape(20.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = BotanicalGreen,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            containerColor = FrostedWhite,
            labelColor = CharcoalText,
            iconColor = BotanicalGreen
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = HairlineBorder,
            selectedBorderColor = BotanicalGreen
        )
    )
}

@Composable
fun ActiveMissionHeroCard(
    mission: Mission,
    userMission: UserMission?,
    onTrackClick: () -> Unit
) {
    val progress = userMission?.progress ?: 1.2
    val target = mission.targetAmount.takeIf { it > 0 } ?: 1.5
    val progressRatio = (progress / target).coerceIn(0.0, 1.0).toFloat()
    val percentText = "${(progressRatio * 100).toInt()}% completed"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SageMist.copy(alpha = 0.95f)),
        border = BorderStroke(1.dp, SageMistBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "ACTIVE MISSION",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MutedSlate,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${mission.title}: KK8 to FSKTM",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = BotanicalGreenDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${String.format("%.1f", progress)} km of ${String.format("%.1f", target)} km",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalText
                )
                Text(
                    text = percentText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.6f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressRatio)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(BotanicalGreen, Color(0xFF5B9E73))
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberXpBg,
                    border = BorderStroke(1.dp, AmberXpBorder)
                ) {
                    Text(
                        text = "+${mission.xpReward} XP",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AmberXP,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, SageMistBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🍃 ", fontSize = 12.sp)
                        Text(
                            text = "0.45 kg CO₂ saved",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BotanicalGreenDark
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Objective: Walk from KK8 dorm to FSKTM faculty. Reach your destination to complete.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onTrackClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BotanicalGreen)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Track Route",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Track Route",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    onSeeAll: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MutedSlate,
            letterSpacing = 1.sp
        )
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) {
                Text(
                    text = "See All",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate
                )
            }
        }
    }
}

@Composable
fun CompactMissionCard(
    mission: Mission,
    userMission: UserMission?,
    onCardClick: () -> Unit,
    onStartClick: () -> Unit
) {
    val status = userMission?.status ?: MissionStatus.AVAILABLE

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = FrostedWhite),
        border = BorderStroke(1.dp, HairlineBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mission.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = mission.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (status == MissionStatus.COMPLETED) "Check-in" else status.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${mission.xpReward} XP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AmberXP
                )
                Spacer(modifier = Modifier.height(6.dp))

                when (status) {
                    MissionStatus.COMPLETED -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CompletedGreenBg
                        ) {
                            Text(
                                text = "Completed ✓",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CompletedGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    MissionStatus.REJECTED -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CoralRedBg
                        ) {
                            Text(
                                text = "Rejected",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CoralRed,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onStartClick,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BotanicalGreen),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = "Start Mission",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BotanicalGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeeklyChallengeCard(
    mission: Mission,
    userMission: UserMission?,
    onCardClick: () -> Unit,
    onStartClick: () -> Unit
) {
    val progress = userMission?.progress?.toInt() ?: 5

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = FrostedWhite),
        border = BorderStroke(1.dp, HairlineBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = mission.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalText
                )
                Text(
                    text = "+${mission.xpReward} XP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AmberXP
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SevenDotStepper(completedCount = progress)
                Text(
                    text = "$progress of 7 days done",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }
        }
    }
}

@Composable
fun StatusBadge(status: MissionStatus) {
    val (bgColor, textColor, label) = when (status) {
        MissionStatus.AVAILABLE -> Triple(
            FrostedWhite,
            BotanicalGreen,
            "Available"
        )
        MissionStatus.ONGOING -> Triple(
            SageMist,
            BotanicalGreenDark,
            "Ongoing"
        )
        MissionStatus.COMPLETED -> Triple(
            CompletedGreenBg,
            CompletedGreen,
            "Completed ✓"
        )
        MissionStatus.REJECTED -> Triple(
            CoralRedBg,
            CoralRed,
            "Rejected"
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

fun MissionCategory.getIcon(): ImageVector {
    return when (this) {
        MissionCategory.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
        MissionCategory.CYCLING -> Icons.AutoMirrored.Filled.DirectionsBike
        MissionCategory.SHUTTLE_BUS -> Icons.Default.DirectionsBus
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun MissionListScreenPreview() {
    val mockMissions = listOf(
        Mission(
            id = "m1",
            title = "Walking Warrior",
            description = "Walk from KK8 dorm to FSKTM faculty.",
            category = MissionCategory.WALKING,
            cycle = MissionCycle.DAILY,
            xpReward = 30,
            targetAmount = 1.5,
            unit = "km"
        ),
        Mission(
            id = "m2",
            title = "Green Commuter",
            description = "UM Shuttle Bus to FBEc",
            category = MissionCategory.SHUTTLE_BUS,
            cycle = MissionCycle.DAILY,
            xpReward = 25,
            targetAmount = 1.0,
            unit = "trip"
        ),
        Mission(
            id = "m3",
            title = "Cycle Explorer",
            description = "2.0 km campus route",
            category = MissionCategory.CYCLING,
            cycle = MissionCycle.DAILY,
            xpReward = 40,
            targetAmount = 2.0,
            unit = "km"
        ),
        Mission(
            id = "m4",
            title = "Seven-Day Eco Streak",
            description = "Complete 7 days eco streak.",
            category = MissionCategory.WALKING,
            cycle = MissionCycle.WEEKLY,
            xpReward = 100,
            targetAmount = 7.0,
            unit = "days"
        )
    )

    val mockUserMissions = mapOf(
        "m1" to UserMission(
            id = "um1",
            userId = "u1",
            missionId = "m1",
            status = MissionStatus.ONGOING,
            progress = 1.2
        ),
        "m2" to UserMission(
            id = "um2",
            userId = "u1",
            missionId = "m2",
            status = MissionStatus.COMPLETED,
            progress = 1.0
        ),
        "m4" to UserMission(
            id = "um4",
            userId = "u1",
            missionId = "m4",
            status = MissionStatus.ONGOING,
            progress = 5.0
        )
    )

    val previewState = MissionUiState(
        isLoading = false,
        missions = mockMissions,
        userMissions = mockUserMissions,
        streakDays = 5
    )

    UMbloomTheme {
        MissionListContent(
            state = previewState,
            snackbarHostState = remember { SnackbarHostState() },
            onMissionClick = {},
            onCategorySelected = {},
            onStartMission = {},
            onRetry = {}
        )
    }
}
