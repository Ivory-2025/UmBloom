package com.umbloom.app.ui.profile

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.ui.home.HomeUiState
import com.umbloom.app.ui.home.HomeViewModel

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    statsViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory()
    )
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(
            "profile_preferences",
            Context.MODE_PRIVATE
        )
    }

    var username by remember {
        mutableStateOf(prefs.getString("username", "") ?: "")
    }

    var faculty by remember {
        mutableStateOf(prefs.getString("faculty", "") ?: "")
    }

    var college by remember {
        mutableStateOf(prefs.getString("college", "") ?: "")
    }

    var saved by remember { mutableStateOf(false) }
    val statsState by statsViewModel.state.collectAsState()

    Scaffold(
        topBar = {
            Surface {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    TextButton(onClick = onBack) {
                        Text("← Back")
                    }

                    Text(
                        text = "My Profile",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                "Edit Profile",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    saved = false
                },
                label = { Text("Username") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = faculty,
                onValueChange = {
                    faculty = it
                    saved = false
                },
                label = { Text("Faculty") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = college,
                onValueChange = {
                    college = it
                    saved = false
                },
                label = { Text("Residential college") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    prefs.edit()
                        .putString("username", username.trim())
                        .putString("faculty", faculty.trim())
                        .putString("college", college.trim())
                        .apply()

                    saved = true
                },
                enabled = username.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Profile")
            }

            if (saved) {
                Text(
                    "Profile saved successfully",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            Text(
                "My Statistics",
                style = MaterialTheme.typography.headlineSmall
            )

            when (val state = statsState) {
                HomeUiState.Loading -> {
                    CircularProgressIndicator()
                }

                is HomeUiState.Error -> {
                    Text("Unable to load statistics")
                    Button(onClick = statsViewModel::load) {
                        Text("Retry")
                    }
                }

                is HomeUiState.Success -> {
                    StatCard(
                        "Total XP",
                        "${state.stats.totalXp} XP"
                    )

                    StatCard(
                        "CO₂ Avoided",
                        "${state.stats.co2AvoidedKg} kg"
                    )

                    StatCard(
                        "Verified Activities",
                        "${state.stats.verifiedActivities}"
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge
            )

            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
