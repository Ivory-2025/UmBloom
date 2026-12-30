package com.umbloom.app.ui.tracking

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.FacultyBuildings
import com.umbloom.app.data.Place
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.WalkingActivityRepository
import com.umbloom.app.data.route.OsmWalkingRouteRepository
import com.umbloom.app.data.route.RouteException
import com.umbloom.app.domain.RoutePoint
import com.umbloom.app.domain.RouteProgress
import com.umbloom.app.domain.WalkingRoute
import com.umbloom.app.domain.headingBetween
import com.umbloom.app.domain.progressAt
import kotlinx.coroutines.CancellationException
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.data.location.StepCounterSource
import com.umbloom.app.domain.TrackingResult
import com.umbloom.app.domain.TrackingSession
import com.umbloom.app.ui.map.shortName
import com.umbloom.app.util.GeoUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

const val GPS_GATE_M = 15f

data class SessionOutcome(
    val arrived: Boolean,
    val result: TrackingResult,
    val steps: Int,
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
    private var preselected = false

    /** Set when the user tapped Start walk on the map. */
    var startWhenReady by mutableStateOf(false)
        private set

    /** Chooses the place the user came from on the map, but never undoes a later choice. */
    fun selectOnce(code: String?, startNow: Boolean) {
        if (preselected || code == null) return
        preselected = true
        if (selectedPlace != null) return
        // Any place on the map can be a destination here, also the bus stops that the list leaves out.
        selectedPlace = places.find { it.code == code }
            ?: PlaceRepository.load(getApplication()).find { it.code == code }
        startWhenReady = startNow && selectedPlace != null
    }

    var isTracking by mutableStateOf(false)
    var status by mutableStateOf("Pick a destination, or start without one.")
    var outcome by mutableStateOf<SessionOutcome?>(null)
    var isSubmitting by mutableStateOf(false)
        private set
    var receipt by mutableStateOf<ActivityReceipt?>(null)
        private set
    var submissionError by mutableStateOf<String?>(null)
        private set

    private var sessionCycling = false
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

    /** Directions during a walk or ride. Null without a route: the trip is recorded all the same. */
    var routeProgress by mutableStateOf<RouteProgress?>(null)
        private set
    var route by mutableStateOf<WalkingRoute?>(null)
        private set
    var routeFailed by mutableStateOf(false)
        private set

    /** Where the user is, and the direction they walk in, for the map during a walk. */
    var position by mutableStateOf<RoutePoint?>(null)
        private set
    var heading by mutableStateOf<Float?>(null)
        private set
    private var headingFrom: RoutePoint? = null
    private var routeJob: Job? = null
    private var nextRouteMs = 0L

    val canStart: Boolean
        get() = !isTracking &&
                (accuracyM?.let { it <= GPS_GATE_M } == true)

    private var job: Job? = null
    private var previewJob: Job? = null
    private var stepsJob: Job? = null
    private var session: TrackingSession? = null
    private var serviceRunning = false

    /** Reads GPS before Start so the button can wait for a good fix. */
    fun startPreview() {
        if (previewJob?.isActive == true || isTracking || !locationGranted) return
        previewJob = viewModelScope.launch {
            try {
                LiveLocationSource(getApplication<Application>()).samples()
                    .collect {
                        accuracyM = it.accuracyM
                        position = RoutePoint(it.lat, it.lng)
                    }
            } catch (e: SecurityException) {
                locationGranted = false
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
    }

    fun start(cycling: Boolean = false) {
        val dest = selectedPlace // null for a free walk, which ends when the user taps End walk
        if (!canStart) return
        startWhenReady = false
        job?.cancel(); stepsJob?.cancel(); stopPreview()
        outcome = null
        receipt = null
        submissionError = null
        sessionCycling = cycling
        isTracking = true
        distanceSoFarM = 0; pointsUsed = 0; elapsedSec = 0; remainingM = null; liveSteps = null; stepSensorMissing = false
        routeJob?.cancel(); route = null; routeProgress = null; routeFailed = false; nextRouteMs = 0
        heading = null; headingFrom = null

        val s = TrackingSession(dest?.let { FacultyBuildings.arrivalPoints(getApplication(), it) }.orEmpty())
        session = s
        // Android only allows a location service once location permission is granted.
        serviceRunning = locationGranted
        if (serviceRunning) {
            TrackingService.start(getApplication(), (if (cycling) "Ride" else "Walk") + dest?.let { " to ${it.name}" }.orEmpty())
        }

        val source = LiveLocationSource(getApplication<Application>())
        status = "Tracking live GPS..."
        if (!cycling) startStepCounting()

        job = viewModelScope.launch {
            val arrived = source.samples().firstOrNull { sample ->
                val done = s.onSample(sample, liveSteps)
                if (dest != null && sample.accuracyM <= GPS_GATE_M) updateRoute(sample, dest)
                updatePosition(sample)
                accuracyM = sample.accuracyM
                distanceSoFarM = s.distanceM.toInt()
                pointsUsed = s.acceptedPoints
                elapsedSec = s.elapsedSec
                remainingM = s.remainingM?.toInt()
                done
            } != null
            finish(arrived)
        }
    }

    /** The heading comes from the last 8 metres, because GPS drifts a little when the user stands still. */
    private fun updatePosition(sample: LocationSample) {
        val here = RoutePoint(sample.lat, sample.lng)
        position = here
        val from = headingFrom
        if (from == null) headingFrom = here
        else if (GeoUtils.haversineM(from.lat, from.lng, here.lat, here.lng) >= 8) {
            heading = headingBetween(from, here)
            headingFrom = here
        }
    }

    /** Loads the route once, and again when the user has left it, at most every 30 seconds. */
    private fun updateRoute(sample: LocationSample, dest: Place) {
        routeProgress = route?.progressAt(sample.lat, sample.lng)
        val needed = route == null || routeProgress?.offRoute == true
        if (!needed || routeJob?.isActive == true || sample.timeMs < nextRouteMs) return
        nextRouteMs = sample.timeMs + 30_000
        routeJob = viewModelScope.launch {
            try {
                val found = OsmWalkingRouteRepository.route(
                    RoutePoint(sample.lat, sample.lng), RoutePoint(dest.lat, dest.lng), dest.shortName, sessionCycling
                )
                route = found
                routeFailed = false
                routeProgress = found.progressAt(sample.lat, sample.lng)
            } catch (e: RouteException) {
                // No directions for now. The trip is still recorded.
                routeFailed = true
            }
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
        status = "Pick a destination, or start without one."
    }

    fun submit(missionId: String?) {
        val finished = outcome ?: return
        val stepsOk = finished.stepsAvailable || finished.cycling
        if (isSubmitting || receipt != null ||
            !stepsOk || finished.result.durationSec <= 0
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
                submissionError = "Your trip is not saved yet. Check your connection and sign-in, then try again."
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

    private fun finish(arrived: Boolean) {
        isTracking = false
        stepsJob?.cancel()
        routeJob?.cancel()
        val r = session?.result()
        if (r == null) {
            status = "No usable location points yet"
        } else {
            outcome = SessionOutcome(
                arrived, r, liveSteps ?: 0, liveSteps != null && !stepSensorMissing, sessionCycling
            )
            status = if (arrived) "Arrived at ${selectedPlace?.name}" else "Trip ended"
        }
        if (arrived && serviceRunning) {
            TrackingService.showArrived(getApplication(), selectedPlace?.name ?: "your destination")
        } else {
            stopService()
        }
        startPreview()
    }
}