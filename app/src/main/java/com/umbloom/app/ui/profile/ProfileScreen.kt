package com.umbloom.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.data.profile.ProfileRecord
import com.umbloom.app.data.profile.ProfileRepository
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.home.HomeUiState
import com.umbloom.app.ui.home.HomeViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    sessionViewModel: SessionViewModel,
    statsViewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory())
) {
    val repository = remember { ProfileRepository() }
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<ProfileRecord?>(null) }
    var nickname by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var college by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val stats by statsViewModel.state.collectAsState()

    LaunchedEffect(attempt) {
        loading = true
        error = null
        try {
            val loaded = repository.load()
            profile = loaded
            nickname = loaded.nickname.orEmpty()
            faculty = loaded.faculty.orEmpty()
            college = loaded.residentialCollege.orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your profile."
        } finally {
            loading = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("My Profile", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary)
        if (loading) {
            CircularProgressIndicator()
        } else if (profile == null) {
            Text(error ?: "Profile unavailable.")
            Button(onClick = { attempt++ }) { Text("Retry") }
        } else {
            OutlinedTextField(nickname, { nickname = it; message = null },
                label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(faculty, { faculty = it; message = null },
                label = { Text("Faculty") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(college, { college = it; message = null },
                label = { Text("Residential college") }, modifier = Modifier.fillMaxWidth())
            Button(
                enabled = nickname.isNotBlank() && !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    saving = true
                    error = null
                    message = null
                    scope.launch {
                        try {
                            val saved = repository.save(ProfileRecord(nickname.trim(), faculty.trim(), college.trim()))
                            profile = saved
                            sessionViewModel.updateProfile(saved.nickname.orEmpty(), saved.faculty.orEmpty(), saved.residentialCollege.orEmpty())
                            message = "Profile saved"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Could not save your profile."
                        } finally {
                            saving = false
                        }
                    }
                }
            ) { Text(if (saving) "Saving…" else "Save Profile") }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        HorizontalDivider()
        Text("My Statistics", style = MaterialTheme.typography.titleLarge)
        when (val state = stats) {
            HomeUiState.Loading -> CircularProgressIndicator()
            is HomeUiState.Error -> {
                Text(state.message)
                Button(onClick = statsViewModel::load) { Text("Retry statistics") }
            }
            is HomeUiState.Success -> {
                StatCard("Total XP", "${state.stats.totalXp} XP")
                StatCard("CO₂ Avoided", "${state.stats.co2AvoidedKg} kg")
                StatCard("Verified Activities", "${state.stats.verifiedActivities}")
            }
        }
        HorizontalDivider()
        // AppNavigation returns to Login when the session ends.
        OutlinedButton(onClick = { sessionViewModel.logout() }, modifier = Modifier.fillMaxWidth()) {
            Text("Sign out")
        }
    }
}

@Composable
private fun StatCard(title: String, value: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}
