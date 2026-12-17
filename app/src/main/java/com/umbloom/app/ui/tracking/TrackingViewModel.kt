package com.umbloom.app.ui.tracking

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.Place
import com.umbloom.app.data.PlaceRepository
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
    var status by mutableStateOf("Pick a destination")
    var outcome by mutableStateOf<SessionOutcome?>(null)

    private var job: Job? = null

    fun start() {
        val dest = selectedPlace ?: return
        job?.cancel()
        outcome = null
        status = "Tracking..."
        val route = selectedRoute
        val session = TrackingSession(destLat = dest.lat, destLng = dest.lng)

        job = viewModelScope.launch {
            val source = ReplayLocationSource(getApplication(), route.fileName, 20.0)
            val arrived = source.samples().firstOrNull { session.onSample(it) } != null
            val r = session.result()
            if (r == null) {
                status = "No usable location points"
            } else {
                val steps = (r.distanceM / 1000.0 * route.stepsPerKm).toInt()
                outcome = SessionOutcome(arrived, r, steps)
                status = if (arrived) "Arrived at ${dest.name}"
                else "Route ended before reaching ${dest.name}"
            }
        }
    }
}
