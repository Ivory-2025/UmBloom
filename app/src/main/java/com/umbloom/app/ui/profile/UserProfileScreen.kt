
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.umbloom.app.ui.auth.SessionViewModel

private val Ink = Color(0xFF1B3D1F)
private val Leaf = Color(0xFF43A047)
private val Gold = Color(0xFFFFB300)
private val Track = Color(0xFFDCEDC8)
private val SoftBg = Color(0xFFF5F8F4)
private val MutedText = Color(0xFF5D725F)
private val Danger = Color(0xFFC62828)

// Local UI data used for Compose Preview.
data class LocalProfileUiState(
    val userName: String = "Xin Rou",
    val email: String = "xinrou@um.edu.my",
    val faculty: String = "FSKTM",
    val residentialCollege: String = "KK10",
    val totalXp: Int = 130,
    val levelNumber: Int = 2,
    val levelTitle: String = "Sprout",
    val nextLevelXp: Int = 300,
    val nextLevelTitle: String = "Green Explorer",
    val co2AvoidedKg: Double = 1.8,
    val verifiedActivities: Int = 4
)

@Composable
fun ProfileScreen(
    sessionViewModel: SessionViewModel? = null,
    initialState: LocalProfileUiState = LocalProfileUiState(),
    onSaveProfile: (userName: String, faculty: String, residentialCollege: String) -> Unit = { _, _, _ -> },
    onSignOut: () -> Unit = {}
) {
    // Observe the current signed-in user's session state.
    val sessionState = sessionViewModel
        ?.uiState
        ?.collectAsState()
        ?.value

    // Preview uses local data. The real app uses SessionViewModel data.
    var previewProfile by remember {
        mutableStateOf(initialState)
    }

    val profile = if (sessionViewModel == null) {
        previewProfile
    } else {
        LocalProfileUiState(
            userName = sessionState?.userName.orEmpty(),
            email = sessionState?.userEmail.orEmpty(),
            faculty = sessionState?.faculty.orEmpty(),
            residentialCollege = sessionState?.residentialCollege.orEmpty(),
            totalXp = 0,
            levelNumber = sessionState?.level ?: 1,
            levelTitle = when (sessionState?.level ?: 1) {
                1 -> "Seedling"
                2 -> "Sprout"
                3 -> "Green Explorer"
                else -> "Eco Champion"
            },
            nextLevelXp = 300,
            nextLevelTitle = "Green Explorer",
            co2AvoidedKg = 0.0,
            verifiedActivities = 0
        )
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val displayName = profile.userName.ifBlank { "Friend" }

    val progress = if (profile.nextLevelXp > 0) {
        (profile.totalXp.toFloat() / profile.nextLevelXp).coerceIn(0f, 1f)
    } else {
        1f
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
                email = profile.email,
                levelNumber = profile.levelNumber,
                levelTitle = profile.levelTitle,
                onEditClick = { showEditDialog = true }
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

        item {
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
                                    text = "${(profile.nextLevelXp - profile.totalXp).coerceAtLeast(0)} XP to ${profile.nextLevelTitle}",
                                    fontSize = 12.sp,
                                    color = MutedText
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Track
                            ) {
                                Text(
                                    text = "${profile.totalXp} XP",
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
                            progress = { progress },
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
                    value = "${"%.1f".format(profile.co2AvoidedKg)} kg",
                    label = "CO₂ Avoided",
                    accent = Leaf,
                    modifier = Modifier.weight(1f)
                )

                StatTile(
                    icon = Icons.Outlined.CheckCircle,
                    value = "${profile.verifiedActivities}",
                    label = "Verified Actions",
                    accent = Color(0xFF2E7D32),
                    modifier = Modifier.weight(1f)
                )
            }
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
                                onClick = { showEditDialog = true },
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
                            value = profile.faculty.ifBlank { "Not set" }
                        )

                        InfoRow(
                            icon = Icons.Outlined.Home,
                            label = "Residential College",
                            value = profile.residentialCollege.ifBlank { "Not set" }
                        )

                        Spacer(Modifier.height(2.dp))

                        OutlinedButton(
                            onClick = { showEditDialog = true },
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
                    color = Color(0xFFFDECEC)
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
            initialName = profile.userName,
            initialFaculty = profile.faculty,
            initialCollege = profile.residentialCollege,
            onDismiss = { showEditDialog = false },
            onSave = { name, faculty, college ->

                if (sessionViewModel == null) {
                    // Local update for Compose Preview only.
                    previewProfile = previewProfile.copy(
                        userName = name,
                        faculty = faculty,
                        residentialCollege = college
                    )

                    showEditDialog = false
                    statusBanner = "Preview profile updated."
                } else {
                    // Update the currently signed-in user's Supabase profile.
                    sessionViewModel.updateProfile(
                        userName = name,
                        faculty = faculty,
                        residentialCollege = college,
                        onSuccess = {
                            onSaveProfile(name, faculty, college)
                            showEditDialog = false
                            statusBanner = "Profile updated successfully!"
                        },
                        onFailure = { error ->
                            statusBanner = error
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun ProfileHeader(
    displayName: String,
    email: String,
    levelNumber: Int,
    levelTitle: String,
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
                            Color(0xFF2E6B3A),
                            Color(0xFF5FA366)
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
                    .background(Color(0xFFFFE57F), CircleShape)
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
                    text = "Lv.$levelNumber · $levelTitle",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink
                )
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

                OutlinedTextField(
                    value = faculty,
                    onValueChange = { faculty = it },
                    label = { Text("Faculty (e.g. FSKTM)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = college,
                    onValueChange = { college = it },
                    label = { Text("Residential College (e.g. KK10)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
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
                        enabled = isValid,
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
                            "Save",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ProfileScreenPreview() {
    ProfileScreen()
}
