package com.umbloom.app.ui.tracking

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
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
fun TrackingScreen(vm: TrackingViewModel = viewModel()) {
    val context = LocalContext.current
    val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    var query by remember { mutableStateOf("") }
    val filtered = vm.places.filter {
        it.name.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.start() else vm.permissionDenied()
    }

    fun onStartClicked() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (vm.useReplay || granted) vm.start()
        else permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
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
                Switch(checked = vm.useReplay, onCheckedChange = { vm.useReplay = it }, enabled = !vm.isTracking)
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

        if (vm.isTracking) {
            Button(onClick = { vm.stop() }, modifier = Modifier.fillMaxWidth()) { Text("Stop") }
        } else {
            Button(
                onClick = { onStartClicked() },
                enabled = vm.selectedPlace != null,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start") }
        }

        Text(vm.status)
        vm.outcome?.let {
            Text("Distance: ${it.result.distanceM.toInt()} m")
            Text("Duration: ${it.result.durationSec} s")
            Text("Steps: ${it.steps}")
        }
    }
}
