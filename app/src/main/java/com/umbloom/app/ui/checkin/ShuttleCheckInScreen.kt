package com.umbloom.app.ui.checkin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.WalkingActivityRepository
import com.umbloom.app.data.activity.rejectionText
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.domain.CHECK_IN_RADIUS_M
import com.umbloom.app.domain.NearestStop
import com.umbloom.app.domain.goodForCheckIn
import com.umbloom.app.domain.nearestStop
import com.umbloom.app.ui.map.distanceText
import com.umbloom.app.ui.map.shortName
import com.umbloom.app.ui.tracking.ActivityRewards
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Shuttle check-in (FR4.2): the app finds the nearest bus stop from the phone's location.
 * The button works within 150 m of a stop, and the server checks the distance again.
 */
@Composable
fun ShuttleCheckInScreen(onDone: () -> Unit, onCheckedIn: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repository = remember { WalkingActivityRepository() }

    var locationOk by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var places by remember { mutableStateOf(PlaceRepository.load(context)) }
    var fix by remember { mutableStateOf<LocationSample?>(null) }
    var busy by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<ActivityReceipt?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        locationOk = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || locationOk
    }
    fun askPermission() = launcher.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    )

    LaunchedEffect(Unit) {
        if (!locationOk) askPermission()
        places = PlaceRepository.loadWithFallback(context)
    }

    // Follow the phone while this screen is open, so the distance changes as the user walks to the stop.
    LaunchedEffect(locationOk) {
        if (locationOk) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            fix = null
            try {
                LiveLocationSource(context).samples().collect {
                    if (it.goodForCheckIn(System.currentTimeMillis())) fix = it
                }
            } catch (e: SecurityException) {
                locationOk = false
            }
        }
    }

    fun checkIn(stopCode: String, at: LocationSample) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val result = repository.checkInBus(stopCode, at.lat, at.lng)
                receipt = result
                if (result.accepted) onCheckedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Check-in failed. Check your connection and sign-in, then try again."
            } finally {
                busy = false
            }
        }
    }

    val here = fix
    ShuttleCheckInContent(
        locationOk = locationOk,
        nearest = here?.let { nearestStop(places, it.lat, it.lng) },
        busy = busy,
        receipt = receipt,
        error = error,
        onAllowLocation = { askPermission() },
        onCheckIn = { stop -> if (here != null) checkIn(stop.stop.code, here) },
        onTryAgain = { receipt = null },
        onDone = onDone
    )
}

@Composable
internal fun ShuttleCheckInContent(
    locationOk: Boolean,
    nearest: NearestStop?,
    busy: Boolean,
    receipt: ActivityReceipt?,
    error: String?,
    onAllowLocation: () -> Unit,
    onCheckIn: (NearestStop) -> Unit,
    onTryAgain: () -> Unit,
    onDone: () -> Unit
) {
    val radius = CHECK_IN_RADIUS_M.toInt()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Shuttle check-in", style = MaterialTheme.typography.headlineSmall)
        when {
            receipt?.accepted == true -> {
                ActivityRewards(receipt)
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
            receipt != null -> {
                Text("Check-in was not accepted", style = MaterialTheme.typography.titleMedium)
                Text(rejectionText(receipt.reason))
                OutlinedButton(onClick = onTryAgain, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
            !locationOk -> {
                Text(
                    "Your location is needed to check that you are at a bus stop. If the pop-up does not " +
                        "appear, allow it in Settings > Apps > UMbloom > Permissions."
                )
                Button(onClick = onAllowLocation, modifier = Modifier.fillMaxWidth()) { Text("Allow location") }
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Go back") }
            }
            else -> {
                Text("Taking the UM shuttle? Check in when you are within $radius m of the bus stop.")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (nearest == null) {
                            Text("Finding your location…", style = MaterialTheme.typography.titleMedium)
                            Text("This works best outside, with GPS turned on.")
                        } else {
                            Text("Nearest bus stop")
                            Text(
                                nearest.stop.shortName,
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                            )
                            Text("${distanceText(nearest.distanceM)} away")
                            if (!nearest.inRange) Text(
                                "Too far to check in. Move closer to the stop.",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { nearest?.let(onCheckIn) },
                    enabled = nearest?.inRange == true && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Checking in…" else "Check in") }
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
        }
    }
}
