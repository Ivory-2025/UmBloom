package com.umbloom.app.ui.tracking

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.BuildConfig
import com.umbloom.app.data.Place
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.WalkingActivityRepository
import kotlinx.coroutines.CancellationException
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.data.location.LocationSource
import com.umbloom.app.data.location.ReplayLocationSource
import com.umbloom.app.data.location.StepCounterSource
import com.umbloom.app.domain.REPLAY_ROUTES
import com.umbloom.app.domain.TrackingResult
import com.umbloom.app.domain.TrackingSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

const val GPS_GATE_M = 15f

data class SessionOutcome(
    val arrived: Boolean,
    val result: TrackingResult,
    val steps: Int,
    val replayed: Boolean,
    val stepsAvailable: Boolean,
    val cycling: Boolean = false
)

class TrackingViewModel(app: Application) : AndroidViewModel(app) {

    // Destinations for the picker: start from the bundled CSV, then refresh from the table.
    var places by mutableStateOf(destinations(PlaceRepository.load(app)))
        private set

    init {
        viewModelScope.launch {
            places = destinations(PlaceRepository.loadWithFallback(getApplication()))
        }
    }

    private fun destinations(all: List<Place>) =
        all.filter { it.type != "bus_stop" && it.type != "campus" }

    var selectedPlace by mutableStateOf<Place?>(null)
    var selectedRoute by mutableStateOf(REPLAY_ROUTES.first())
    var useReplay by mutableStateOf(false)
    var isTracking by mutableStateOf(false)
    var status by mutableStateOf("Pick a destination")
    var outcome by mutableStateOf<SessionOutcome?>(null)
    var isSubmitting by mutableStateOf(false)
        private set
    var receipt by mutableStateOf<ActivityReceipt?>(null)
        private set
    var submissionError by mutableStateOf<String?>(null)
        private set

    private var sessionReplay = false
    private var sessionCycling = false
    val isReplaying: Boolean get() = sessionReplay
    private val activityRepository = WalkingActivityRepository()

    var locationGranted by mutableStateOf(false)
    var stepsEnabled by mutableStateOf(false)
    var accuracyM by mutableStateOf<Float?>(null)
    var distanceSoFarM by mutableStateOf(0)
    var pointsUsed by mutableStateOf(0)
    var elapsedSec by mutableStateOf(0L)
    var remainingM by mutableStateOf<Int?>(null)
    var liveSteps by mutableStateOf<Int?>(null)
    var stepSensorMissing by mutableStateOf(false)

    val canStart: Boolean
        get() = selectedPlace != null && !isTracking &&
                (useReplay || (accuracyM?.let { it <= GPS_GATE_M } == true))

    private var job: Job? = null
    private var previewJob: Job? = null
    private var stepsJob: Job? = null
    private var session: TrackingSession? = null
    private var stepsPerKm = 0
    private var serviceRunning = false

    /** Reads GPS before Start so the button can wait for a good fix. */
    fun startPreview() {
        if (previewJob?.isActive == true || isTracking || useReplay || !locationGranted) return
        previewJob = viewModelScope.launch {
            try {
                LiveLocationSource(getApplication<Application>()).samples()
                    .collect { accuracyM = it.accuracyM }
            } catch (e: SecurityException) {
                locationGranted = false
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
    }

    /** Preselects the recorded route that matches the mission type (debug replay). */
    fun selectReplayFor(cycling: Boolean) {
        val type = if (cycling) "cycling" else "walking"
        if (!isTracking) selectedRoute = REPLAY_ROUTES.first { it.type == type }
    }

    fun start(cycling: Boolean = false) {
        val dest = selectedPlace ?: return
        if (!canStart) return
        job?.cancel(); stepsJob?.cancel(); stopPreview()
        outcome = null
        receipt = null
        submissionError = null
        sessionReplay = useReplay
        sessionCycling = cycling
        isTracking = true
        distanceSoFarM = 0; pointsUsed = 0; elapsedSec = 0; remainingM = null; liveSteps = null; stepSensorMissing = false

        val s = TrackingSession(destLat = dest.lat, destLng = dest.lng)
        session = s
        // Android only allows a location service once location permission is granted.
        serviceRunning = locationGranted
        if (serviceRunning) {
            TrackingService.start(getApplication(), "${if (cycling) "Ride" else "Walk"} to ${dest.name}")
        }

        val source: LocationSource
        if (useReplay) {
            stepsPerKm = selectedRoute.stepsPerKm          // simulated steps for replay
            source = ReplayLocationSource(getApplication<Application>(), selectedRoute.fileName, 20.0)
            status = "Replaying route..."
        } else {
            stepsPerKm = 0
            source = LiveLocationSource(getApplication<Application>())
            status = "Tracking live GPS... ${if (cycling) "ride" else "walk"} to ${dest.name}"
            if (!cycling) startStepCounting()
        }

        job = viewModelScope.launch {
            val arrived = source.samples().firstOrNull { sample ->
                val done = s.onSample(sample, if (sessionReplay) null else liveSteps)
                accuracyM = sample.accuracyM
                distanceSoFarM = s.distanceM.toInt()
                pointsUsed = s.acceptedPoints
                elapsedSec = s.elapsedSec
                remainingM = s.remainingM?.toInt()
                if (sessionReplay && !sessionCycling) liveSteps = simulatedSteps(s.distanceM)
                done
            } != null
            finish(arrived)
        }
    }

    fun stop() {
        job?.cancel()
        finish(false)
    }

    /** The user has seen the result, or the trip ended, so the background service can stop. */
    fun stopService() {
        if (serviceRunning) TrackingService.stop(getApplication())
        serviceRunning = false
    }

    override fun onCleared() = stopService()

    fun resetOutcome() {
        if (isSubmitting) return
        outcome = null
        receipt = null
        submissionError = null
        status = "Pick a destination"
    }

    fun submit(missionId: String) {
        val finished = outcome ?: return
        // Replays can be submitted in debug builds only (evening tests and the demo video).
        val replayBlocked = finished.replayed && !BuildConfig.DEBUG
        val stepsOk = finished.stepsAvailable || finished.replayed || finished.cycling
        if (isSubmitting || receipt != null || !finished.arrived || replayBlocked ||
            !stepsOk || finished.result.durationSec <= 0 || missionId.isBlank()
        ) return
        viewModelScope.launch {
            isSubmitting = true
            submissionError = null
            try {
                receipt = activityRepository.submit(
                    missionId, if (finished.cycling) "cycling" else "walking", finished.result, finished.steps
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                submissionError = "Could not submit the trip. Check your connection and sign-in, then try again."
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun startStepCounting() {
        if (!stepsEnabled) return
        val counter = StepCounterSource(getApplication<Application>())
        if (!counter.isAvailable) { stepSensorMissing = true; return }
        liveSteps = 0
        stepsJob = viewModelScope.launch {
            var base: Float? = null
            counter.totals().collect { total ->
                val b = base ?: total
                base = b
                liveSteps = (total - b).toInt()
            }
        }
    }

    private fun simulatedSteps(distanceM: Double) = (distanceM / 1000.0 * stepsPerKm).toInt()

    private fun finish(arrived: Boolean) {
        isTracking = false
        stepsJob?.cancel()
        val r = session?.result()
        if (r == null) {
            status = "No usable location points yet"
        } else {
            val steps = if (sessionReplay) simulatedSteps(r.distanceM) else (liveSteps ?: 0)
            outcome = SessionOutcome(
                arrived, r, steps, sessionReplay, liveSteps != null && !stepSensorMissing, sessionCycling
            )
            val name = selectedPlace?.name ?: "destination"
            status = if (arrived) "Arrived at $name" else "Stopped before reaching $name"
        }
        if (arrived && serviceRunning) {
            TrackingService.showArrived(getApplication(), selectedPlace?.name ?: "your destination")
        } else {
            stopService()
        }
        if (!useReplay) startPreview()
    }
}