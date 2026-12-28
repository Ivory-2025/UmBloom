package com.umbloom.app.ui.tracking

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbloom.app.domain.REPLAY_ROUTES

@Composable
fun TrackingScreen(
    vm: TrackingViewModel = viewModel(),
    missionId: String? = null,
    cycling: Boolean = false,
    doneLabel: String = "Back to mission",
    onAccepted: () -> Unit = {},
    onDone: () -> Unit = {}
) {
    // Refresh the mission progress as soon as the walk is accepted, whichever way the user leaves.
    LaunchedEffect(vm.receipt) { if (vm.receipt?.accepted == true) onAccepted() }

    val finished = vm.outcome
    if (finished != null) {
        // Runs only when the user is looking at the result, not while the app is in the background.
        LaunchedEffect(finished) { vm.stopService() }
        WalkingResultScreen(
            outcome = finished,
            missionId = missionId,
            isSubmitting = vm.isSubmitting,
            receipt = vm.receipt,
            error = vm.submissionError,
            doneLabel = doneLabel,
            onSubmit = { if (missionId != null) vm.submit(missionId) },
            onRetryWalk = { vm.resetOutcome() },
            onDone = onDone
        )
        return
    }
    val context = LocalContext.current
    val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    var query by remember { mutableStateOf("") }
    val filtered = vm.places.filter {
        it.name.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true)
    }

    fun has(p: String) =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        vm.locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        vm.stepsEnabled = Build.VERSION.SDK_INT < 29 ||
                result[Manifest.permission.ACTIVITY_RECOGNITION] == true
    }

    fun askPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 29 && !cycling) perms += Manifest.permission.ACTIVITY_RECOGNITION
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(perms.toTypedArray())
    }

    LaunchedEffect(Unit) {
        vm.locationGranted = has(Manifest.permission.ACCESS_FINE_LOCATION)
        vm.stepsEnabled = Build.VERSION.SDK_INT < 29 || has(Manifest.permission.ACTIVITY_RECOGNITION)
        val canNotify = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)
        if (!vm.locationGranted || (!vm.stepsEnabled && !cycling) || !canNotify) askPermissions()
    }
    LaunchedEffect(cycling) { vm.selectReplayFor(cycling) }

    // keep reading GPS before Start so the button knows when the fix is good
    LaunchedEffect(vm.locationGranted, vm.useReplay) {
        if (vm.locationGranted && !vm.useReplay) vm.startPreview() else vm.stopPreview()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (missionId != null) {
            Text(
                text = if (cycling) "Cycling mission" else "Walking mission",
                style = MaterialTheme.typography.titleLarge
            )
        } else {
            Text(
                "No walking mission is in progress, so this walk will not count. " +
                    "Start one under Missions first.",
                color = MaterialTheme.colorScheme.error
            )
        }
        Text("Where are you going?", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search") }, modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(Modifier.weight(1f)) {
            items(filtered, key = { it.code }) { p ->
                val selected = vm.selectedPlace?.code == p.code
                Text(
                    text = p.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.selectedPlace = p }
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .padding(12.dp)
                )
            }
        }

        if (isDebug) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = vm.useReplay,
                    onCheckedChange = { vm.useReplay = it },
                    enabled = !vm.isTracking
                )
                Spacer(Modifier.width(8.dp))
                Text(if (vm.useReplay) "Replay route (debug)" else "Live GPS")
            }
            if (vm.useReplay) {
                REPLAY_ROUTES.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.selectedRoute = r },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = vm.selectedRoute == r, onClick = { vm.selectedRoute = r })
                        Text(r.label)
                    }
                }
            }
        }

        if (!vm.useReplay) {
            if (!vm.locationGranted) {
                Text("Location permission is needed to track your trip. If the pop-up does not appear, allow it in Settings > Apps > UMbloom > Permissions.")
                Button(onClick = { askPermissions() }) { Text("Allow location") }
            } else {
                Text(
                    vm.accuracyM?.let { "GPS accuracy: ${it.toInt()} m (need ${GPS_GATE_M.toInt()} m or better)" }
                        ?: "Locating..."
                )
            }
        }

        val ready = vm.useReplay || (vm.accuracyM?.let { it <= GPS_GATE_M } == true)
        Button(
            onClick = { vm.start(cycling) },
            enabled = vm.canStart,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (ready) "Start" else "Locating...") }

        Text(vm.status)
    }

    if (vm.isTracking) {
        TrackingPopup(
            destination = vm.selectedPlace?.name.orEmpty(),
            cycling = cycling,
            steps = vm.liveSteps,
            stepsHint = when {
                vm.isReplaying -> "Replay with simulated steps"
                vm.stepSensorMissing -> "This phone has no step sensor"
                !vm.stepsEnabled -> "Allow Physical activity to count steps"
                else -> null
            },
            distanceM = vm.distanceSoFarM,
            elapsedSec = vm.elapsedSec,
            remainingM = vm.remainingM,
            onStop = { vm.stop() }
        )
    }
}
