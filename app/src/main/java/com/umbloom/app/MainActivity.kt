package com.umbloom.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.data.location.ReplayLocationSource
import com.umbloom.app.ui.theme.UMbloomTheme
import com.umbloom.app.util.GeoUtils
import kotlinx.coroutines.launch
import com.umbloom.app.domain.TrackingSession
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // TEMPORARY TEST (tracking session)
        lifecycleScope.launch {
            val session = TrackingSession(destLat = 3.121335834, destLng = 101.6537621)
            ReplayLocationSource(
                applicationContext, "route_walk_KK8_UMCentral_drawn.gpx", 50.0
            ).samples().first { session.onSample(it) }
            val r = session.result()
            Log.d("TRACK", "arrived: ${r?.distanceM?.toInt()} m in ${r?.durationSec} s")
        }
        enableEdgeToEdge()
        setContent {
            UMbloomTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Greeting(
                        name = "Android",
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    UMbloomTheme {
        Greeting("Android")
    }
}