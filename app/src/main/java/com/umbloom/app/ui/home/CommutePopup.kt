package com.umbloom.app.ui.home

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.commute.CommuteAdvice
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.MutedSlate
import java.util.Locale
import kotlin.math.roundToInt

/** Walk or shuttle before the next class, from the weather forecast (FR6.2). */
@Composable
fun CommutePopup(
    state: CommuteUiState,
    onClassTimeChosen: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val classTime = when (state) {
        CommuteUiState.NoClassTime -> null
        is CommuteUiState.Loading -> state.classTime
        is CommuteUiState.Ready -> state.advice.classTime
        is CommuteUiState.Error -> state.classTime
    }
    val pickTime = {
        val (hour, minute) = (classTime ?: "10:00").split(":").map { it.toInt() }
        TimePickerDialog(
            context,
            { _, h, m -> onClassTimeChosen(String.format(Locale.US, "%02d:%02d", h, m)) },
            hour, minute, true
        ).show()
    }

    HomePopup("Weather tip for your class", onDismiss) {
        when (state) {
            CommuteUiState.NoClassTime -> {
                Text(
                    "Set your class time. UMbloom checks the weather forecast and suggests walking or the shuttle.",
                    Modifier.padding(vertical = 6.dp), fontSize = 13.sp, color = MutedSlate
                )
                Button(
                    onClick = pickTime,
                    colors = ButtonDefaults.buttonColors(containerColor = BotanicalGreen, contentColor = Color.White)
                ) { Text("Set class time") }
            }
            is CommuteUiState.Loading -> {
                Text("Checking the weather…", fontSize = 13.sp, color = MutedSlate)
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp), color = BotanicalGreen
                )
            }
            is CommuteUiState.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "The suggestion could not be loaded.",
                    Modifier.weight(1f), fontSize = 13.sp, color = MutedSlate
                )
                TextButton(onClick = onRetry) { Text("Try again", color = BotanicalGreen) }
            }
            is CommuteUiState.Ready -> AdviceContent(state.advice)
        }
        if (classTime != null) {
            TextButton(onClick = pickTime, modifier = Modifier.align(Alignment.End)) {
                Text("Class at $classTime · Change", color = BotanicalGreen)
            }
        }
    }
}

@Composable
private fun AdviceContent(advice: CommuteAdvice) {
    Row(
        Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (advice.takeShuttle) "🚌" else "🚶", fontSize = 28.sp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                (if (advice.takeShuttle) "Take the shuttle " else "Walk ") + advice.day,
                fontWeight = FontWeight.SemiBold, color = CharcoalText
            )
            Text(advice.advice, fontSize = 13.sp, lineHeight = 18.sp, color = CharcoalText)
            Text(
                "Rain chance ${advice.rainChance}%" +
                    (advice.temperatureC?.let { " · ${it.roundToInt()} °C" } ?: ""),
                fontSize = 12.sp, color = MutedSlate
            )
        }
    }
    // Open-Meteo's licence (CC BY 4.0) requires this link next to the data
    Text(
        buildAnnotatedString {
            withLink(
                LinkAnnotation.Url(
                    "https://open-meteo.com/",
                    TextLinkStyles(SpanStyle(color = MutedSlate, textDecoration = TextDecoration.Underline))
                )
            ) { append("Weather data by Open-Meteo.com") }
        },
        Modifier.padding(bottom = 4.dp),
        fontSize = 11.sp
    )
}
