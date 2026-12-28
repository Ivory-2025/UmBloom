package com.umbloom.app.ui.steps

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbloom.app.data.steps.PhoneStepsReceipt
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.FrostedWhite
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import java.util.Locale

/** Today's steps on the Missions page, or a button that asks for the permission to count them. */
@Composable
fun PhoneStepsCard(state: PhoneStepsState, onPermissionAnswered: () -> Unit) {
    if (state == PhoneStepsState.Loading) return
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        onPermissionAnswered()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = FrostedWhite),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("👟", fontSize = 22.sp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (state is PhoneStepsState.Counting) {
                        String.format(Locale.US, "%,d steps today", state.today)
                    } else "Count steps all day",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalText
                )
                Text(
                    when (state) {
                        is PhoneStepsState.Counting ->
                            if (state.saved) "Counted by your phone, also while the app is closed."
                            else "Not saved yet. Open the app again when you are online."
                        PhoneStepsState.Unavailable ->
                            "Update Google Play services to count steps while the app is closed."
                        else ->
                            if (refused) "Allow Physical activity in the app settings to count your steps."
                            else "Your phone counts your steps while the app is closed. " +
                                "UMbloom saves only the total of each day."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
            if (state == PhoneStepsState.NeedsPermission && Build.VERSION.SDK_INT >= 29) {
                Button(onClick = {
                    // Android stops showing its question after a refusal, so open the settings then
                    if (refused) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    } else launcher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }) { Text(if (refused) "Settings" else "Turn on") }
            }
        }
    }
}

/** What the steps counted while the app was closed have won. */
@Composable
fun PhoneStepsRewardDialog(receipt: PhoneStepsReceipt, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your steps paid off") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(String.format(Locale.US, "%,d steps today", receipt.stepsToday))
                receipt.missionsCompleted.forEach { Text("Mission completed: $it", fontWeight = FontWeight.Bold) }
                if (receipt.xpAwarded > 0) Text("XP earned: +${receipt.xpAwarded}")
                if (receipt.leveledUp) Text("Level up! You are now Level ${receipt.newLevel}")
                if (receipt.badgesUnlocked.isNotEmpty()) {
                    Text("Badges unlocked: ${receipt.badgesUnlocked.joinToString { it.replace('_', ' ') }}")
                }
                if (receipt.plantsUnlocked.isNotEmpty()) {
                    Text("New plants for your garden: ${receipt.plantsUnlocked.joinToString { it.replace('_', ' ') }}")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } }
    )
}
