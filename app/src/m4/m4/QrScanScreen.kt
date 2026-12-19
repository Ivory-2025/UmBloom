package com.umbloom.ui.m4

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@Composable
fun QrScanScreen(
    userId: String,
    onResult: (ActivityResult) -> Unit,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
        )
    }
    var scanning by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Camera permission is needed to scan the shuttle QR code.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Permission")
            }
            TextButton(onClick = onBack) { Text("Go Back") }
        }
        return
    }

    // Camera preview + ML Kit analyzer
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            val executor = Executors.newSingleThreadExecutor()
            val scanner = BarcodeScanning.getClient()

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && scanning) {
                        val image = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                barcodes.firstOrNull()?.rawValue?.let { code ->
                                    scanning = false
                                    // Call checkin_bus RPC via supabase-kt
                                    scope.launch {
                                        try {
                                            val res = io.github.jan.supabase.SupabaseClientProvider.client
                                                .postgrest.rpc(
                                                    "checkin_bus",
                                                    buildJsonObject {
                                                        put("p_user_id", userId)
                                                        put("p_stop_code", code)
                                                    }
                                                ).decodeAs<CheckinResponse>()
                                            onResult(
                                                ActivityResult(
                                                    accepted = res.accepted,
                                                    reason = res.reason,
                                                    activityId = res.activityId,
                                                    xpAwarded = res.xpAwarded,
                                                    totalXp = res.totalXp,
                                                    oldLevel = res.oldLevel,
                                                    newLevel = res.newLevel,
                                                    leveledUp = res.leveledUp,
                                                    badgesUnlocked = res.badgesUnlocked,
                                                    plantsUnlocked = res.plantsUnlocked,
                                                    currentStreak = res.currentStreak,
                                                    streakUpdated = res.streakUpdated
                                                )
                                            )
                                        } catch (e: Exception) {
                                            errorMsg = "Check-in failed: ${e.message}"
                                            scanning = true
                                        }
                                    }
                                }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )

    // Overlay
    Box(Modifier.fillMaxSize()) {
        if (errorMsg != null) {
            Card(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
            ) {
                Text(errorMsg!!, modifier = Modifier.padding(12.dp))
            }
        } else {
            Text(
                "Point at the shuttle stop QR code",
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                color = androidx.compose.ui.graphics.Color.White
            )
        }
    }
}

// Response data class matching checkin_bus JSON
data class CheckinResponse(
    val accepted: Boolean,
    val reason: String? = null,
    val activityId: String? = null,
    val xpAwarded: Int = 0,
    val totalXp: Int = 0,
    val oldLevel: Int = 0,
    val newLevel: Int = 0,
    val leveledUp: Boolean = false,
    val badgesUnlocked: List<String> = emptyList(),
    val plantsUnlocked: List<String> = emptyList(),
    val currentStreak: Int = 0,
    val streakUpdated: Boolean = false
)
