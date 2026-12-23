package com.umbloom.app.ui.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.MutedSlate
import java.util.Locale

/** Live numbers during a walk or ride. It closes when the user arrives or taps the end button. */
@Composable
fun TrackingPopup(
    destination: String,
    cycling: Boolean,
    steps: Int?,
    stepsHint: String?,
    distanceM: Int,
    elapsedSec: Long,
    remainingM: Int?,
    onStop: () -> Unit
) {
    // The back button does nothing here, so a walk is not ended by accident.
    Dialog(onDismissRequest = {}) {
        val view = LocalView.current
        DisposableEffect(view) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    if (cycling) "Ride in progress" else "Walk in progress",
                    style = MaterialTheme.typography.titleLarge
                )
                Text("To $destination", color = MutedSlate, textAlign = TextAlign.Center)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (cycling) distanceText(distanceM) else steps?.let { String.format(Locale.US, "%,d", it) } ?: "-",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 72.sp,
                        lineHeight = 80.sp,
                        color = BotanicalGreen
                    )
                    Text(if (cycling) "distance" else "steps", style = MaterialTheme.typography.titleMedium)
                    if (!cycling) stepsHint?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (!cycling) Stat(distanceText(distanceM), "walked")
                    Stat(timeText(elapsedSec), "time")
                    Stat(remainingM?.let { distanceText(it) } ?: "-", "to go")
                }

                Text(
                    "Keep this screen open. It closes by itself when you arrive.",
                    style = MaterialTheme.typography.bodySmall, color = MutedSlate, textAlign = TextAlign.Center
                )
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = BotanicalGreen, contentColor = Color.White)
                ) { Text(if (cycling) "End ride" else "End walk") }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
    }
}

internal fun distanceText(metres: Int): String =
    if (metres < 1000) "$metres m" else String.format(Locale.US, "%.2f km", metres / 1000.0)

internal fun timeText(seconds: Long): String = String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
