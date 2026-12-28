package com.umbloom.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The server counts days in Malaysia time, so the app does too. */
val MALAYSIA: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")

/**
 * Steps that Google Play services counts on this phone, also while the app is closed.
 * No Google account is needed. It keeps at most 10 days, and starts after the first [read].
 */
class PhoneStepsSource(private val context: Context) {

    val isAvailable: Boolean
        get() = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
            context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE
        ) == ConnectionResult.SUCCESS

    val hasPermission: Boolean
        get() = Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED

    /** Steps for each Malaysia day with steps. Turns counting on when it isn't on yet. */
    @SuppressLint("MissingPermission") // the caller checks hasPermission
    suspend fun read(now: Instant = Instant.now()): Map<LocalDate, Int> {
        val client = FitnessLocal.getLocalRecordingClient(context)
        val days = runCatching { readDays(client, now) }.getOrDefault(emptyMap())
        // Subscribing again hides the steps counted before it. So only do it when there is nothing to lose.
        if (days.isEmpty()) client.subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).await()
        return days
    }

    @SuppressLint("MissingPermission")
    private suspend fun readDays(client: LocalRecordingClient, now: Instant): Map<LocalDate, Int> {
        val firstDay = now.atZone(MALAYSIA).toLocalDate().minusDays(9)
        val request = LocalDataReadRequest.Builder()
            .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
            .bucketByTime(1, TimeUnit.DAYS) // from midnight, because the range starts at midnight
            .setTimeRange(
                firstDay.atStartOfDay(MALAYSIA).toEpochSecond(), now.epochSecond, TimeUnit.SECONDS
            )
            .build()
        return client.readData(request).await().buckets.associate { bucket ->
            val day = Instant.ofEpochSecond(bucket.getStartTime(TimeUnit.SECONDS))
                .atZone(MALAYSIA).toLocalDate()
            day to bucket.dataSets.flatMap { it.dataPoints }
                .sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() }
        }.filterValues { it > 0 }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
