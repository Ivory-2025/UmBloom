package com.umbloom.app.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.assistant.AssistantRepository
import com.umbloom.app.data.assistant.ChatTurn
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMistBorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class ChatMessage(val text: String, val fromUser: Boolean, val mapUrl: String? = null)

private const val HISTORY_MESSAGES = 6

/** The last messages, sent along so that the assistant understands a follow-up question. */
internal fun List<ChatMessage>.toHistory(): List<ChatTurn> =
    takeLast(HISTORY_MESSAGES).map { ChatTurn(if (it.fromUser) "user" else "model", it.text) }

private val exampleQuestions = listOf(
    "Is the Central Library open now?",
    "How do I walk from KK8 to FSKTM?",
    "How do I earn more XP?",
    "Where can I recycle on campus?"
)

@Composable
fun AssistantScreen(onBack: () -> Unit) {
    val repository = remember { AssistantRepository() }
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun send(text: String = input) {
        val question = text.trim()
        val history = messages.toList().toHistory()
        input = ""
        error = null
        busy = true
        messages.add(ChatMessage(question, true))
        scope.launch {
            try {
                val reply = repository.ask(question, history)
                messages.add(ChatMessage(reply.answer, false, reply.mapUrl))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "AI Help is unavailable. Check your connection and try again."
                // The question goes back into the box, not twice into the chat
                messages.removeAt(messages.lastIndex)
                input = question
            } finally { busy = false }
        }
    }

    AssistantChat(
        messages = messages,
        input = input,
        busy = busy,
        error = error,
        onInputChange = { input = it },
        onSend = { send() },
        onExample = { send(it) },
        onOpenLink = { url ->
            runCatching { uriHandler.openUri(url) }
                .onFailure { error = "No app on this phone can open the map." }
        },
        onBack = onBack
    )
}

/** The chat page: the user's messages on the right, the assistant's on the left. */
@Composable
internal fun AssistantChat(
    messages: List<ChatMessage>,
    input: String,
    busy: Boolean,
    error: String?,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onExample: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    // Clearing the focus closes the keyboard: on a scroll, on a tap in the chat, and on Send.
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) focusManager.clearFocus() }

    // Keep the newest message in view. Item 0 is the introduction.
    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size + if (busy) 1 else 0)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Text("Eco AI Help", style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary)
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f)
                .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ChatBubble(fromUser = false) {
                    Text("Hi! Ask me about UM transport, libraries, recycling, walking routes, or how UMbloom works.")
                }
            }
            if (messages.isEmpty()) items(exampleQuestions) { example ->
                OutlinedButton(onClick = { onExample(example) }, enabled = !busy) { Text(example) }
            }
            items(messages) { message ->
                ChatBubble(message.fromUser) {
                    Text(message.text)
                    message.mapUrl?.let { url ->
                        TextButton(onClick = { onOpenLink(url) }, contentPadding = PaddingValues(0.dp)) {
                            Text("See route on map")
                        }
                        TextButton(
                            onClick = { onOpenLink("https://www.openstreetmap.org/fixthemap") },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Report map error", color = MutedSlate)
                        }
                    }
                }
            }
            if (busy) item {
                ChatBubble(fromUser = false) { Text("Thinking…", color = MutedSlate) }
            }
        }
        error?.let {
            Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error)
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask a campus question") },
                shape = RoundedCornerShape(28.dp),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                )
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    focusManager.clearFocus()
                    onSend()
                },
                enabled = input.isNotBlank() && !busy,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = BotanicalGreen, contentColor = Color.White
                )
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send") }
        }
    }
}

/** As wide as its text, up to 300 dp. The square corner points to whoever wrote it. */
@Composable
private fun ChatBubble(fromUser: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 300.dp),
            color = if (fromUser) BotanicalGreen else Color.White,
            contentColor = if (fromUser) Color.White else CharcoalText,
            border = if (fromUser) null else BorderStroke(1.dp, SageMistBorder),
            shape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp,
                bottomStart = if (fromUser) 20.dp else 4.dp,
                bottomEnd = if (fromUser) 4.dp else 20.dp
            )
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), content = content)
        }
    }
}
