package com.umbloom.app.ui.checkin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.umbloom.app.data.activity.ActivityReceipt
import com.umbloom.app.data.activity.WalkingActivityRepository
import com.umbloom.app.data.activity.rejectionText
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.ui.tracking.ActivityRewards
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/**
 * Shuttle check-in (FR4.2): scan the QR code at a UM shuttle stop.
 * The server checks the stop code and that the phone is within 150 m of the stop.
 * The QR code holds the stop code from the locations table, e.g. "BUS_FSKTM"
 * (an "umbloom:" prefix is also accepted).
 */
@Composable
fun QrScanScreen(onDone: () -> Unit, onCheckedIn: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { WalkingActivityRepository() }

    fun granted(p: String) =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    var cameraOk by remember { mutableStateOf(granted(Manifest.permission.CAMERA)) }
    var locationOk by remember { mutableStateOf(granted(Manifest.permission.ACCESS_FINE_LOCATION)) }
    var busy by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<ActivityReceipt?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        cameraOk = result[Manifest.permission.CAMERA] == true || cameraOk
        locationOk = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || locationOk
    }
    LaunchedEffect(Unit) {
        if (!cameraOk || !locationOk) launcher.launch(
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION)
        )
    }

    fun checkIn(rawValue: String) {
        if (busy) return
        busy = true
        error = null
        val stopCode = rawValue.trim().removePrefix("umbloom:").uppercase()
        scope.launch {
            try {
                val fix = withTimeoutOrNull(15_000) { LiveLocationSource(context).samples().first() }
                receipt = if (fix == null) {
                    error = "Could not get your location. Go outside or turn on GPS, then scan again."
                    null
                } else {
                    repository.checkInBus(stopCode, fix.lat, fix.lng)
                }
                if (receipt?.accepted == true) onCheckedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                error = "Location permission is needed to check in."
            } catch (e: Exception) {
                error = "Check-in failed. Check your connection and sign-in, then try again."
            } finally {
                busy = false
            }
        }
    }

    // ---- result
    receipt?.let { r ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Shuttle check-in", style = MaterialTheme.typography.headlineSmall)
            if (r.accepted) {
                ActivityRewards(r)
            } else {
                Text("Check-in was not accepted", style = MaterialTheme.typography.titleMedium)
                Text(rejectionText(r.reason))
                OutlinedButton(onClick = { receipt = null }, modifier = Modifier.fillMaxWidth()) {
                    Text("Scan again")
                }
            }
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
        return
    }

    // ---- permissions
    if (!cameraOk || !locationOk) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Camera and location access are needed to check in at a shuttle stop.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION))
            }) { Text("Allow access") }
            TextButton(onClick = onDone) { Text("Go back") }
        }
        return
    }

    // ---- camera
    Box(Modifier.fillMaxSize()) {
        CameraPreview(onCode = { if (!busy) checkIn(it) })
        Card(Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    busy -> CircularProgressIndicator()
                    error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
                    else -> Text("Point the camera at the QR code at the shuttle stop")
                }
                TextButton(onClick = onDone) { Text("Cancel") }
            }
        }
    }
}

/** Back camera preview that reports the first QR value it reads. */
@OptIn(ExperimentalGetImage::class) // needed to read ImageProxy.image for ML Kit
@Composable
private fun CameraPreview(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var lastCode by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { proxy ->
                    val media = proxy.image
                    if (media == null) {
                        proxy.close()
                        return@setAnalyzer
                    }
                    val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                    scanner.process(image)
                        .addOnSuccessListener { codes ->           // runs on the main thread
                            val value = codes.firstOrNull()?.rawValue
                            if (value != null && value != lastCode) {
                                lastCode = value
                                onCode(value)
                            }
                        }
                        .addOnCompleteListener { proxy.close() }
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
    // Same code can be scanned again after an error.
    LaunchedEffect(lastCode) {
        if (lastCode != null) {
            delay(5_000)
            lastCode = null
        }
    }
}
