package com.umbloom.app.domain

data class ReplayRoute(
    val label: String,
    val fileName: String,
    val type: String,        // "walking", "cycling", "car"
    val stepsPerKm: Int      // simulated, GPX has no step data
)

val REPLAY_ROUTES = listOf(
    ReplayRoute("Walk KK8 to UM Central (drawn)", "route_walk_KK8_UMCentral_drawn.gpx", "walking", 1300),
    ReplayRoute("Cycle KK8 to UM Central (drawn)", "route_cycle_KK8_UMCentral_drawn.gpx", "cycling", 0),
    ReplayRoute("Car KK8 to UM Central (drawn)", "route_car_KK8_UMCentral_drawn.gpx", "car", 0)
)