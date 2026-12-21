package com.umbloom.app.ui.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.location.LiveLocationSource
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun MapScreen(onStartTracking: () -> Unit, onScanShuttle: () -> Unit = {}) {
    val context = LocalContext.current
    // Start with the bundled CSV so markers show instantly, then refresh from the table.
    var places by remember { mutableStateOf(PlaceRepository.load(context).filter { it.type != "campus" }) }
    LaunchedEffect(Unit) {
        places = PlaceRepository.loadWithFallback(context).filter { it.type != "campus" }
    }
    var myLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = it[Manifest.permission.ACCESS_FINE_LOCATION] == true }

    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    // current position (FR2.2)
    LaunchedEffect(granted) {
        if (granted) {
            try {
                LiveLocationSource(context).samples().collect { myLocation = GeoPoint(it.lat, it.lng) }
            } catch (e: SecurityException) {
                granted = false
            }
        }
    }

    val mapView = remember {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
            controller.setCenter(GeoPoint(3.1208, 101.6544))   // UM campus
        }
    }

    DisposableEffect(mapView) {
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { map ->
                map.overlays.clear()
                places.forEach { p ->
                    val m = Marker(map)
                    m.position = GeoPoint(p.lat, p.lng)
                    m.title = p.name
                    m.snippet = p.type.replace("_", " ")
                    m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    map.overlays.add(m)
                }
                myLocation?.let { loc ->
                    val me = Marker(map)
                    me.position = loc
                    me.title = "You are here"
                    val dot = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(0xFF1E88E5.toInt())                    // blue
                        setStroke(5, android.graphics.Color.WHITE)
                        setSize(48, 48)
                    }
                    me.icon = dot
                    me.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    map.overlays.add(me)
                }
                map.invalidate()
            }
        )

        if (!granted) {
            Column(
                Modifier.align(Alignment.TopCenter).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Location is off, so your position is not shown. Allow it to see where you are.")
                Button(onClick = {
                    launcher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                }) { Text("Allow location") }
            }
        }

        Column(
            Modifier.align(Alignment.BottomStart).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onScanShuttle) { Text("Scan shuttle QR") }
            Button(onClick = onStartTracking) { Text("Track a walk") }
        }

        Button(
            onClick = { myLocation?.let { mapView.controller.animateTo(it) } },
            enabled = myLocation != null,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Text("Centre on me") }
    }
}