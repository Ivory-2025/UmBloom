package com.umbloom.app.ui.assistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.assistant.AssistantRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class ChatMessage(val text: String, val fromUser: Boolean, val mapUrl: String? = null)

@Composable
fun AssistantScreen(onBack: () -> Unit) {
    val repository = remember { AssistantRepository() }
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun openLink(url: String) {
        runCatching { uriHandler.openUri(url) }
            .onFailure { error = "No app on this phone can open the map." }
    }
    Column(
        Modifier.fillMaxSize().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Text("Eco AI Help", style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Ask about campus sustainability or transport, or the walking route between two places.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            items(messages) { message ->
                Surface(
                    color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(if (message.fromUser) "You" else "Eco Assistant",
                            style = MaterialTheme.typography.labelMedium)
                        Text(message.text)
                        message.mapUrl?.let { url ->
                            Row {
                                TextButton(onClick = { openLink(url) }) { Text("See route on map") }
                                TextButton(onClick = { openLink("https://www.openstreetmap.org/fixthemap") }) {
                                    Text("Report map error")
                                }
                            }
                        }
                    }
                }
            }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedTextField(input, { input = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Ask a campus question") }, maxLines = 4)
        Button(
            enabled = input.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val question = input.trim()
                input = ""
                error = null
                busy = true
                messages.add(ChatMessage(question, true))
                scope.launch {
                    try {
                        val reply = repository.ask(question)
                        messages.add(ChatMessage(reply.answer, false, reply.mapUrl))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = "AI Help is unavailable. Check your connection and try again."
                        input = question
                    } finally { busy = false }
                }
            }
        ) { Text(if (busy) "Waiting…" else "Send") }
    }
}
