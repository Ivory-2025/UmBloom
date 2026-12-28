package com.umbloom.app.ui.mission

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.MissionStatus
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.domain.missionDeadline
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
import com.umbloom.app.ui.theme.CoralRedBorder
import com.umbloom.app.ui.theme.FrostedWhite
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMist
import com.umbloom.app.ui.theme.SageMistBorder
import com.umbloom.app.ui.theme.UMbloomTheme
import com.umbloom.app.ui.theme.WarmCreamBg

/** Whole numbers as they are, anything else with one decimal: 3000, 0.8. */
internal fun amountText(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissionDetailScreen(
    missionId: String,
    viewModel: MissionViewModel,
    onBackClick: () -> Unit,
    onMissionStarted: (MissionCategory) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(missionId) {
        viewModel.selectMission(missionId)
    }

    val mission = state.missions.find { it.id == missionId }
    val userMission = mission?.let { state.userMissions[it.id] }
    val status = userMission?.status ?: MissionStatus.AVAILABLE

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mission Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalText
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BotanicalGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = WarmCreamBg
                )
            )
        },
        containerColor = WarmCreamBg
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(WarmCreamBg)
        ) {
            when {
                state.isLoading -> {
                    LoadingView(message = "Loading mission details...")
                }

                mission == null -> {
                    ErrorView(
                        message = "Mission with ID '$missionId' not found.",
                        onRetry = { viewModel.loadMissions() }
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Title & Category Header Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = SageMist.copy(alpha = 0.95f)),
                            border = BorderStroke(1.dp, SageMistBorder)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(BotanicalGreen),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = mission.category.getIcon(),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = mission.category.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = BotanicalGreenDark
                                            )
                                            Text(
                                                text = "${mission.cycle.displayName} Challenge",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedSlate
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = AmberXpBg,
                                        border = BorderStroke(1.dp, AmberXpBorder)
                                    ) {
                                        Text(
                                            text = "+${mission.xpReward} XP",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberXP,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = mission.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CharcoalText
                                )
                            }
                        }

                        // Objective & Requirements Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = FrostedWhite),
                            border = BorderStroke(1.dp, HairlineBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Objective & Requirements",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CharcoalText
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = mission.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlate
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.TaskAlt,
                                        contentDescription = null,
                                        tint = BotanicalGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Target: ${amountText(mission.targetAmount)} ${mission.unit}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CharcoalText
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = BotanicalGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (mission.category == MissionCategory.STREAK) "Validity: Starts again after every 7 days"
                                        else "Validity: Reset ${mission.cycle.displayName.lowercase()}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlate
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = BotanicalGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Deadline: ${missionDeadline(mission)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CharcoalText
                                    )
                                }
                            }
                        }

                        // Status & Progress Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = FrostedWhite),
                            border = BorderStroke(1.dp, HairlineBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Current Status",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CharcoalText
                                    )
                                    StatusBadge(status = status)
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                val progress = userMission?.progress ?: 0.0
                                val progressRatio = if (mission.targetAmount > 0) {
                                    (progress / mission.targetAmount).coerceIn(0.0, 1.0).toFloat()
                                } else 0f

                                if (status != MissionStatus.AVAILABLE) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Completed: ${amountText(progress)} / ${amountText(mission.targetAmount)} ${mission.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSlate
                                        )
                                        Text(
                                            text = "${(progressRatio * 100).toInt()}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BotanicalGreen
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { progressRatio },
                                        color = BotanicalGreen,
                                        trackColor = SageMist,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape),
                                    )
                                }

                                // Rejection Alert (FR3.5)
                                if (status == MissionStatus.REJECTED) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CoralRedBg,
                                        border = BorderStroke(1.dp, CoralRedBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = "Rejection Reason",
                                                tint = CoralRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "Mission Rejected",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CoralRed
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = userMission?.rejectionReason
                                                        ?: "Requirements not fulfilled.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CoralRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Start / Action Button
                        val isStarting = state.startingMissionId == mission.id
                        val isShuttle = mission.category == MissionCategory.SHUTTLE_BUS
                        val isCycling = mission.category == MissionCategory.CYCLING
                        val canTrack = isShuttle || isCycling || mission.category == MissionCategory.WALKING
                        if (mission.category == MissionCategory.STREAK) {
                            Text(
                                "This mission counts by itself. Every day with an accepted walk, ride or " +
                                    "shuttle check-in adds one day, and a missed day starts again from zero.",
                                color = MutedSlate
                            )
                        } else if (mission.category == MissionCategory.SPECIAL) {
                            Text(
                                "This mission counts by itself. Every walk, ride or shuttle check-in that " +
                                    "earns XP adds one trip.",
                                color = MutedSlate
                            )
                        } else if (!canTrack && status != MissionStatus.COMPLETED) {
                            Text("Tracking for this mission type is not available here.")
                        }
                        state.errorMessage?.let { Text(it, color = CoralRed) }

                        if (mission.category != MissionCategory.STREAK && mission.category != MissionCategory.SPECIAL) Button(
                            onClick = {
                                if (status == MissionStatus.ONGOING) {
                                    onMissionStarted(mission.category)
                                } else if (status == MissionStatus.AVAILABLE) {
                                    viewModel.startMission(
                                        missionId = mission.id,
                                        onStarted = { onMissionStarted(mission.category) }
                                    )
                                }
                            },
                            enabled = canTrack && (status == MissionStatus.AVAILABLE || status == MissionStatus.ONGOING) && !isStarting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (status == MissionStatus.COMPLETED) CompletedGreen else BotanicalGreen,
                                disabledContainerColor = SageMist
                            )
                        ) {
                            if (isStarting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Starting Mission...")
                            } else {
                                val icon = when (status) {
                                    MissionStatus.AVAILABLE -> Icons.Default.PlayArrow
                                    MissionStatus.ONGOING -> Icons.Default.TaskAlt
                                    MissionStatus.COMPLETED -> Icons.Default.CheckCircle
                                    MissionStatus.REJECTED -> Icons.Default.ErrorOutline
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val btnText = when (status) {
                                    MissionStatus.AVAILABLE -> "Start Mission"
                                    MissionStatus.ONGOING -> when {
                                        isShuttle -> "Check in at a bus stop"
                                        isCycling -> "Record a ride"
                                        else -> "Resume Walking Mission"
                                    }
                                    MissionStatus.COMPLETED -> "Completed"
                                    MissionStatus.REJECTED -> "Mission Rejected"
                                }
                                Text(
                                    text = btnText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun MissionDetailScreenPreview() {
    UMbloomTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WarmCreamBg)
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SageMist.copy(alpha = 0.95f)),
                border = BorderStroke(1.dp, SageMistBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Walking Warrior: KK8 to FSKTM",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalText
                    )
                }
            }
        }
    }
}
