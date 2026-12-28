package com.umbloom.app.ui.assistant

import com.umbloom.app.data.assistant.ChatTurn
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryTest {
    @Test
    fun keepsWhoWroteEachMessage() {
        val chat = listOf(ChatMessage("Is the library open?", true), ChatMessage("Yes, until 10 pm.", false))

        assertEquals(
            listOf(ChatTurn("user", "Is the library open?"), ChatTurn("model", "Yes, until 10 pm.")),
            chat.toHistory()
        )
    }

    @Test
    fun sendsOnlyTheLastSixMessages() {
        val chat = (1..10).map { ChatMessage("message $it", it % 2 == 1) }

        assertEquals((5..10).map { "message $it" }, chat.toHistory().map { it.text })
    }
}
