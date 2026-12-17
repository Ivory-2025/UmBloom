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
import androidx.compose.foundation.layout.Box
import com.umbloom.app.ui.tracking.TrackingScreen
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            UMbloomTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) { TrackingScreen() }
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