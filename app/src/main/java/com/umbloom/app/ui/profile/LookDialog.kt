package com.umbloom.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val Ink = Color(0xFF12332A)
private val Leaf = Color(0xFF2C6E49)

/** Lets the user choose one of the built-in pictures and headers. Nothing can be uploaded. */
@Composable
fun LookDialog(
    name: String,
    initialPicture: ProfilePicture,
    initialHeader: ProfileHeaderStyle,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ProfilePicture, ProfileHeaderStyle) -> Unit
) {
    var picture by rememberSaveable { mutableStateOf(initialPicture) }
    var header by rememberSaveable { mutableStateOf(initialHeader) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White
        ) {
            Column {
                // Preview of both choices together
                Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.TopCenter) {
                    Canvas(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))) {
                        drawProfileHeader(header)
                    }
                    ProfilePictureImage(
                        picture, name, 72.dp,
                        Modifier.align(Alignment.BottomCenter).border(4.dp, Color.White, CircleShape)
                    )
                }

                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionTitle("Picture")
                    ProfilePicture.entries.chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { option ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    ProfilePictureImage(
                                        option, name, 50.dp,
                                        Modifier.choice(option.label, option == picture, CircleShape, !saving) { picture = option }
                                    )
                                }
                            }
                        }
                    }
                    SectionTitle("Header")
                    ProfileHeaderStyle.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { option ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    val shape = RoundedCornerShape(12.dp)
                                    Box(
                                        Modifier.fillMaxWidth().height(54.dp)
                                            .choice(option.label, option == header, shape, !saving) { header = option }
                                            .clip(shape)
                                    ) {
                                        Canvas(Modifier.fillMaxSize()) { drawProfileHeader(option) }
                                    }
                                    Text(option.label, fontSize = 11.sp, color = Ink, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (error != null) Text(error, fontSize = 13.sp, color = Color(0xFFB5443F))
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel", color = Ink) }
                    Button(
                        onClick = { onSave(picture, header) },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(containerColor = Leaf, contentColor = Color.White)
                    ) { Text(if (saving) "Saving..." else "Save") }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)

/** Makes an option tappable, with a green ring around the chosen one. */
private fun Modifier.choice(
    label: String,
    chosen: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    enabled: Boolean,
    onClick: () -> Unit
) = this
    .semantics { contentDescription = label; selected = chosen }
    .border(3.dp, if (chosen) Leaf else Color.Transparent, shape)
    .padding(if (chosen) 5.dp else 0.dp)
    .clip(shape)
    .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
