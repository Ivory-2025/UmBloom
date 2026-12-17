package com.umbloom.app.ui.tracking

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.Place
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.data.location.LocationSource
import com.umbloom.app.data.location.ReplayLocationSource
import com.umbloom.app.domain.REPLAY_ROUTES
import com.umbloom.app.domain.TrackingResult
import com.umbloom.app.domain.TrackingSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class SessionOutcome(
    val arrived: Boolean,
    val result: TrackingResult,
    val steps: Int
)

class TrackingViewModel(app: Application) : AndroidViewModel(app) {

    // bus stops and the campus centre are not destinations
    val places: List<Place> = PlaceRepository.load(app)
        .filter { it.type != "bus_stop" && it.type != "campus" }

    var selectedPlace by mutableStateOf<Place?>(null)
    var selectedRoute by mutableStateOf(REPLAY_ROUTES.first())
    var useReplay by mutableStateOf(false)      // debug builds only; release always uses live GPS
    var isTracking by mutableStateOf(false)
    var status by mutableStateOf("Pick a destination")
    var outcome by mutableStateOf<SessionOutcome?>(null)

    private var job: Job? = null
    private var session: TrackingSession? = null
    private var stepsPerKm = 0

    fun start() {
        val dest = selectedPlace ?: return
        job?.cancel()
        outcome = null
        isTracking = true

        val s = TrackingSession(destLat = dest.lat, destLng = dest.lng)
        session = s

        val source: LocationSource
        if (useReplay) {
            stepsPerKm = selectedRoute.stepsPerKm          // simulated steps for replay
            source = ReplayLocationSource(getApplication<Application>(), selectedRoute.fileName, 20.0)
            status = "Replaying route..."
        } else {
            stepsPerKm = 0                                  // real step sensor comes later
            source = LiveLocationSource(getApplication<Application>())
            status = "Tracking live GPS... walk to ${dest.name}"
        }

        job = viewModelScope.launch {
            val arrived = source.samples().firstOrNull { s.onSample(it) } != null
            finish(arrived)
        }
    }

    fun stop() {
        job?.cancel()
        finish(false)
    }

    fun permissionDenied() {
        status = "Location permission is needed to track your walk. Allow it in Settings > Apps > UMbloom > Permissions."
    }

    private fun finish(arrived: Boolean) {
        isTracking = false
        val r = session?.result()
        if (r == null) {
            status = "No usable location points yet"
            return
        }
        val steps = (r.distanceM / 1000.0 * stepsPerKm).toInt()
        outcome = SessionOutcome(arrived, r, steps)
        val name = selectedPlace?.name ?: "destination"
        status = if (arrived) "Arrived at $name" else "Stopped before reaching $name"
    }
}
