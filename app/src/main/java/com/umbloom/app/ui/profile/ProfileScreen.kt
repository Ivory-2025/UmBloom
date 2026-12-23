
package com.umbloom.app.ui.profile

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.data.stats.UserStats
import com.umbloom.app.domain.Levels
import com.umbloom.app.ui.auth.CollegeOptions
import com.umbloom.app.ui.auth.FacultyOptions
import com.umbloom.app.ui.auth.SessionUiState
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.garden.BadgesCard
import com.umbloom.app.ui.garden.GardenUiState
import com.umbloom.app.ui.garden.GardenViewModel
import com.umbloom.app.ui.home.HomeUiState
import com.umbloom.app.ui.home.HomeViewModel

private val Ink = Color(0xFF12332A)
private val Leaf = Color(0xFF2C6E49)
private val Track = Color(0xFFDDE7DC)
private val SoftBg = Color(0xFFF6F5EF)
private val MutedText = Color(0xFF5D725F)
private val Danger = Color(0xFFB5443F)

/** Profile page: account details, live statistics, badges, edit dialog and sign out. */
@Composable
fun ProfileScreen(
    sessionViewModel: SessionViewModel,
    statsViewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory()),
    gardenViewModel: GardenViewModel = viewModel(factory = GardenViewModel.Factory)
) {
    val session by sessionViewModel.uiState.collectAsState()
    val stats by statsViewModel.state.collectAsState()

    val garden by gardenViewModel.state.collectAsState()

    // Reload each time the page opens, so XP and badges from a new activity show up.
    LaunchedEffect(Unit) {
        statsViewModel.load()
        gardenViewModel.load()
    }

    ProfileContent(
        session = session,
        stats = stats,
        garden = garden,
        onReloadGarden = gardenViewModel::load,
        onReloadProfile = sessionViewModel::reloadProfile,
        onReloadStats = statsViewModel::load,
        onSave = sessionViewModel::saveProfile,
        // AppNavigation returns to Login when the session ends.
        onSignOut = sessionViewModel::logout
    )
}

@Composable
private fun ProfileContent(
    session: SessionUiState,
    stats: HomeUiState,
    garden: GardenUiState,
    onReloadGarden: () -> Unit,
    onReloadProfile: () -> Unit,
    onReloadStats: () -> Unit,
    onSave: (
        userName: String,
        faculty: String,
        residentialCollege: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val displayName = session.userName.ifBlank { "Friend" }
    val userStats = (stats as? HomeUiState.Success)?.stats
    val openEditor = {
        saveError = null
        statusBanner = null
        showEditDialog = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProfileHeader(
                displayName = displayName,
                email = session.userEmail,
                levelLabel = userStats?.let {
                    val level = Levels.forXp(it.totalXp)
                    "Lv.${level.number} · ${level.title}"
                },
                onEditClick = openEditor
            )
        }

        if (statusBanner != null) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Track
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = 14.dp,
                            vertical = 10.dp
                        ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Ink
                        )

                        TextButton(
                            onClick = { statusBanner = null }
                        ) {
                            Text(
                                "Dismiss",
                                color = Ink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        session.errorMessage?.let { error ->
            item { RetryCard(message = error, onRetry = onReloadProfile) }
        }

        if (userStats != null) {
            item {
                val next = Levels.nextAfter(Levels.forXp(userStats.totalXp))
                Box(Modifier.padding(horizontal = 16.dp)) {
                    ProfileCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Level Progress",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Ink
                                    )

                                    Text(
                                        text = if (next == null) {
                                            "Highest level reached"
                                        } else {
                                            "${next.minXp - userStats.totalXp} XP to ${next.title}"
                                        },
                                        fontSize = 12.sp,
                                        color = MutedText
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Track
                                ) {
                                    Text(
                                        text = "${userStats.totalXp} XP",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Ink,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 5.dp
                                        )
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { Levels.progressToNext(userStats.totalXp) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = Leaf,
                                trackColor = Track
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        icon = Icons.Outlined.Eco,
                        value = "${"%.1f".format(userStats.co2AvoidedKg)} kg",
                        label = "CO₂ Avoided",
                        accent = Leaf,
                        modifier = Modifier.weight(1f)
                    )

                    StatTile(
                        icon = Icons.Outlined.CheckCircle,
                        value = "${userStats.verifiedActivities}",
                        label = "Verified Actions",
                        accent = Color(0xFF1F4D3A),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            item {
                if (stats is HomeUiState.Error) {
                    RetryCard(
                        message = "Your statistics could not be loaded.",
                        onRetry = onReloadStats
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Leaf)
                    }
                }
            }
        }

        item {
            BadgesCard(garden, onRetry = onReloadGarden, modifier = Modifier.padding(horizontal = 16.dp))
        }

        item {
            Box(Modifier.padding(horizontal = 16.dp)) {
                ProfileCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Campus Profile",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Ink
                            )

                            TextButton(
                                onClick = openEditor,
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 4.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = Leaf,
                                    modifier = Modifier.size(16.dp)
                                )

                                Spacer(Modifier.width(4.dp))

                                Text(
                                    "Edit",
                                    color = Leaf,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        InfoRow(
                            icon = Icons.Outlined.Person,
                            label = "Display Name",
                            value = displayName
                        )

                        InfoRow(
                            icon = Icons.Outlined.School,
                            label = "Faculty",
                            value = session.faculty.ifBlank { "Not set" }
                        )

                        InfoRow(
                            icon = Icons.Outlined.Home,
                            label = "Residential College",
                            value = session.residentialCollege.ifBlank { "Not set" }
                        )

                        Spacer(Modifier.height(2.dp))

                        OutlinedButton(
                            onClick = openEditor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Edit Profile Details",
                                color = Ink,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        item {
            Box(Modifier.padding(horizontal = 16.dp)) {
                Surface(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFAECEA)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = Danger,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            text = "Sign Out",
                            color = Danger,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = session.userName,
            initialFaculty = session.faculty,
            initialCollege = session.residentialCollege,
            saving = saving,
            error = saveError,
            onDismiss = { if (!saving) showEditDialog = false },
            onSave = { name, faculty, college ->
                saving = true
                saveError = null
                onSave(
                    name,
                    faculty,
                    college,
                    {
                        saving = false
                        showEditDialog = false
                        statusBanner = "Profile updated successfully!"
                    },
                    { error ->
                        saving = false
                        saveError = error
                    }
                )
            }
        )
    }
}

@Composable
private fun RetryCard(message: String, onRetry: () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp)) {
        ProfileCard {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message,
                    fontSize = 13.sp,
                    color = Danger,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRetry) {
                    Text("Retry", color = Leaf, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    displayName: String,
    email: String,
    levelLabel: String?,
    onEditClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(
                        RoundedCornerShape(
                            bottomStart = 28.dp,
                            bottomEnd = 28.dp
                        )
                    )
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF12332A),
                            Color(0xFF4B8063)
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                )

                val backHill = Path().apply {
                    moveTo(0f, size.height * 0.78f)
                    quadraticTo(
                        size.width * 0.25f,
                        size.height * 0.56f,
                        size.width * 0.55f,
                        size.height * 0.74f
                    )
                    quadraticTo(
                        size.width * 0.80f,
                        size.height * 0.88f,
                        size.width,
                        size.height * 0.66f
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }

                drawPath(
                    path = backHill,
                    color = Color.White.copy(alpha = 0.08f)
                )

                val frontHill = Path().apply {
                    moveTo(0f, size.height * 0.88f)
                    quadraticTo(
                        size.width * 0.35f,
                        size.height * 0.72f,
                        size.width * 0.68f,
                        size.height * 0.84f
                    )
                    quadraticTo(
                        size.width * 0.88f,
                        size.height * 0.92f,
                        size.width,
                        size.height * 0.78f
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }

                drawPath(
                    path = frontHill,
                    color = Color.White.copy(alpha = 0.12f)
                )

                val leftLeaf = Path().apply {
                    moveTo(size.width * 0.10f, size.height * 0.78f)
                    quadraticTo(
                        size.width * 0.02f,
                        size.height * 0.48f,
                        size.width * 0.20f,
                        size.height * 0.36f
                    )
                    quadraticTo(
                        size.width * 0.24f,
                        size.height * 0.62f,
                        size.width * 0.10f,
                        size.height * 0.78f
                    )
                    close()
                }

                drawPath(
                    path = leftLeaf,
                    color = Color.White.copy(alpha = 0.14f)
                )

                val rightLeaf = Path().apply {
                    moveTo(size.width * 0.86f, size.height * 0.72f)
                    quadraticTo(
                        size.width * 0.76f,
                        size.height * 0.48f,
                        size.width * 0.94f,
                        size.height * 0.34f
                    )
                    quadraticTo(
                        size.width * 0.98f,
                        size.height * 0.58f,
                        size.width * 0.86f,
                        size.height * 0.72f
                    )
                    close()
                }

                drawPath(
                    path = rightLeaf,
                    color = Color.White.copy(alpha = 0.12f)
                )
            }

            Surface(
                onClick = onEditClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.20f)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 7.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit profile",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )

                    Text(
                        text = "Edit",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 36.dp)
                    .size(80.dp)
                    .background(Color(0xFFD9B871), CircleShape)
                    .border(4.dp, SoftBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.take(1).uppercase(),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
            }
        }

        Spacer(Modifier.height(44.dp))

        Text(
            text = displayName,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        if (email.isNotBlank()) {
            Text(
                text = email,
                fontSize = 13.sp,
                color = MutedText
            )
        }

        if (levelLabel != null) {
            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Track
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Leaf, CircleShape)
                    )

                    Text(
                        text = levelLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        content = content
    )
}

@Composable
private fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        accent.copy(alpha = 0.12f),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Text(
                text = label,
                fontSize = 12.sp,
                color = MutedText
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SoftBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 12.dp,
                    vertical = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(Color.White, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Leaf,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = MutedText
                )

                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialFaculty: String,
    initialCollege: String,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var faculty by remember { mutableStateOf(initialFaculty) }
    var college by remember { mutableStateOf(initialCollege) }

    val isValid = name.isNotBlank() &&
            faculty.isNotBlank() &&
            college.isNotBlank()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Leaf,
        focusedLabelColor = Leaf,
        cursorColor = Leaf
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Edit Campus Profile",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OptionDropdown(
                    label = "Faculty",
                    selected = faculty,
                    options = FacultyOptions.map { it.code to it.name },
                    onSelect = { faculty = it }
                )

                OptionDropdown(
                    label = "Residential College",
                    selected = college,
                    options = CollegeOptions.map { it.code to it.name },
                    onSelect = { college = it }
                )

                if (error != null) {
                    Text(text = error, fontSize = 13.sp, color = Danger)
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "Cancel",
                            color = Ink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = {
                            onSave(
                                name.trim(),
                                faculty.trim(),
                                college.trim()
                            )
                        },
                        enabled = isValid && !saving,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Leaf,
                            contentColor = Color.White,
                            disabledContainerColor = Track,
                            disabledContentColor = Ink.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            if (saving) "Saving…" else "Save",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Same fixed lists as onboarding. Saves the short code, shows the full name in the menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionDropdown(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Leaf,
                focusedLabelColor = Leaf
            ),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (code, name) ->
                DropdownMenuItem(
                    text = { Text(name, fontSize = 14.sp) },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ProfileScreenPreview() {
    ProfileContent(
        session = SessionUiState(
            isLoggedIn = true,
            userName = "Xin Rou",
            userEmail = "xinrou@siswa.um.edu.my",
            faculty = "FSKTM",
            residentialCollege = "KK10"
        ),
        stats = HomeUiState.Success(
            UserStats(totalXp = 130, co2AvoidedKg = 1.8, verifiedActivities = 4)
        ),
        garden = GardenUiState(),
        onReloadGarden = {},
        onReloadProfile = {},
        onReloadStats = {},
        onSave = { _, _, _, _, _ -> },
        onSignOut = {}
    )
}
