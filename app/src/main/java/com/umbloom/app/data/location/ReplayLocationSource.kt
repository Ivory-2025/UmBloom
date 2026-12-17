package com.umbloom.app.data.location

import android.content.Context
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class ReplayLocationSource(
    private val context: Context,
    private val fileName: String,          // e.g. "route_walk_KK8_UMCentral_drawn.gpx"
    private val speedFactor: Double = 5.0  // 5.0 = replay 5x faster than real time
) : LocationSource {

    override fun samples(): Flow<LocationSample> = flow {
        val points = context.assets.open("routes/$fileName").use { GpxParser.parse(it) }
        var previousTime: Long? = null
        for (p in points) {
            previousTime?.let { delay(((p.timeMs - it) / speedFactor).toLong()) }
            emit(p)
            previousTime = p.timeMs
        }
    }
}