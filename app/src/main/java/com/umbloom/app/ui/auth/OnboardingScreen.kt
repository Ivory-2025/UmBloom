package com.umbloom.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.WarmCreamBg

data class FacultyOption(
    val code: String,
    val name: String
)

data class CollegeOption(
    val code: String,
    val name: String
)

private val FacultyOptions = listOf(
    FacultyOption("FASS", "Faculty of Arts and Social Sciences"),
    FacultyOption("FAB", "Faculty of Built Environment"),
    FacultyOption("FBEC", "Faculty of Business and Economics (FBEc)"),
    FacultyOption("FSKTM", "Faculty of Computer Science and Information Technology (FSKTM)"),
    FacultyOption("FOD", "Faculty of Dentistry"),
    FacultyOption("FEDU", "Faculty of Education"),
    FacultyOption("FOE", "Faculty of Engineering"),
    FacultyOption("FLL", "Faculty of Languages and Linguistics"),
    FacultyOption("FOL", "Faculty of Law"),
    FacultyOption("FOM", "Faculty of Medicine"),
    FacultyOption("FOP", "Faculty of Pharmacy"),
    FacultyOption("FOS", "Faculty of Science"),
    FacultyOption("FCA", "Faculty of Creative Arts"),
    FacultyOption("FSES", "Faculty of Sports and Exercise Science"),
    FacultyOption("API", "Academy of Islamic Studies (API)"),
    FacultyOption("APM", "Academy of Malay Studies (APM)"),
    FacultyOption("PASUM", "Pusat Asasi Sains (PASUM)")
)

private val CollegeOptions = listOf(
    CollegeOption("UM CAMPUS", "Universiti Malaya (campus centre)"),
    CollegeOption("KK1", "Kolej Kediaman Tuanku Abdul Rahman (KK1)"),
    CollegeOption("KK2", "Kolej Kediaman Ke-2 (KK2)"),
    CollegeOption("KK3", "Kolej Kediaman Ke-3 (KK3)"),
    CollegeOption("KK4", "Kolej Kediaman Ke-4 (KK4)"),
    CollegeOption("KK5", "Kolej Kediaman Ke-5 (KK5)"),
    CollegeOption("KK6", "Kolej Kediaman Ke-6 (KK6)"),
    CollegeOption("KK7", "Kolej Kediaman Ke-7 (KK7)"),
    CollegeOption("KK8", "Kolej Kediaman Ke-8 (KK8)"),
    CollegeOption("KK9", "Kolej Kediaman Tun Syed Zahiruddin (KK9)"),
    CollegeOption("KK10", "Kolej Kediaman Tun Ahmad Zaidi (KK10)"),
    CollegeOption("KK11", "Kolej Kediaman Ke-11 (KK11)"),
    CollegeOption("KK12", "Kolej Kediaman Raja Dr. Nazrin Shah (KK12)"),
    CollegeOption("KK13", "Kolej Kediaman Ke-13 (KK13)"),
    CollegeOption("IH", "International House (Rumah Antarabangsa)"),
    CollegeOption("OFF CAMPUS", "Off-Campus / Non-Resident")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    sessionViewModel: SessionViewModel,
    onOnboardingComplete: () -> Unit
) {
    val state by sessionViewModel.uiState.collectAsState()

    var userName by remember { mutableStateOf(state.userName) }
    var selectedFaculty by remember {
        mutableStateOf(FacultyOptions.find { it.code == state.faculty })
    }
    var selectedCollege by remember {
        mutableStateOf(CollegeOptions.find { it.code == state.residentialCollege })
    }
    var facultyExpanded by remember { mutableStateOf(false) }
    var collegeExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filledCount = listOf(
        userName.isNotBlank(),
        selectedFaculty != null,
        selectedCollege != null
    ).count { it }

    Scaffold(
        containerColor = WarmCreamBg,
        bottomBar = {
            Surface(
                color = WarmCreamBg,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmedName = userName.trim()
                            when {
                                trimmedName.length < 2 -> {
                                    errorMessage = "Please enter a username (at least 2 characters)."
                                }
                                selectedFaculty == null -> {
                                    errorMessage = "Please select your faculty."
                                }
                                selectedCollege == null -> {
                                    errorMessage = "Please select your residential college."
                                }
                                else -> {
                                    errorMessage = null
                                    sessionViewModel.completeOnboarding(
                                        userName = trimmedName,
                                        faculty = selectedFaculty!!.code,
                                        residentialCollege = selectedCollege!!.code,
                                        onSuccess = {
                                            onOnboardingComplete()
                                        }
                                    )
                                }
                            }
                        },
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BotanicalGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Start Missions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PROFILE SETUP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BotanicalGreen
                )
                Text(
                    text = "$filledCount / 3 completed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { filledCount / 3f },
                color = BotanicalGreen,
                trackColor = BotanicalGreen.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Set up your\nUMbloom profile",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = BotanicalGreen
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Used to tailor daily green missions and campus leaderboards.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 1. Display Username
            Text(
                text = "1. Display Username",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = userName,
                onValueChange = {
                    userName = it
                    errorMessage = null
                },
                placeholder = { Text("e.g. Pei Yee") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = BotanicalGreen,
                    unfocusedBorderColor = HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Faculty Dropdown
            Text(
                text = "2. Faculty",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            ExposedDropdownMenuBox(
                expanded = facultyExpanded,
                onExpandedChange = { facultyExpanded = !facultyExpanded }
            ) {
                OutlinedTextField(
                    value = selectedFaculty?.let { "${it.code} — ${it.name}" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text("Select your faculty") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = facultyExpanded)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = BotanicalGreen,
                        unfocusedBorderColor = HairlineBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = facultyExpanded,
                    onDismissRequest = { facultyExpanded = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    FacultyOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = option.code,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BotanicalGreen
                                    )
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                            },
                            onClick = {
                                selectedFaculty = option
                                facultyExpanded = false
                                errorMessage = null
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Residential College Dropdown
            Text(
                text = "3. Residential College",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            ExposedDropdownMenuBox(
                expanded = collegeExpanded,
                onExpandedChange = { collegeExpanded = !collegeExpanded }
            ) {
                OutlinedTextField(
                    value = selectedCollege?.let { "${it.code} — ${it.name}" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text("Select your college / campus area") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = collegeExpanded)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = BotanicalGreen,
                        unfocusedBorderColor = HairlineBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = collegeExpanded,
                    onDismissRequest = { collegeExpanded = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    CollegeOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = option.code,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BotanicalGreen
                                    )
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                            },
                            onClick = {
                                selectedCollege = option
                                collegeExpanded = false
                                errorMessage = null
                            }
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}