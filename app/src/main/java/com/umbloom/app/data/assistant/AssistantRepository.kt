package com.umbloom.app.data.assistant

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/** One earlier message of the chat. [role] is "user" or "model". */
@Serializable
data class ChatTurn(val role: String, val text: String)

/** [mapUrl] is set when the answer is a walking route that can be opened on a map. */
@Serializable
data class AssistantReply(
    val answer: String,
    @SerialName("map_url") val mapUrl: String? = null
)

class AssistantRepository {
    /** [history] holds the last messages before [question], so follow-up questions make sense. */
    suspend fun ask(question: String, history: List<ChatTurn> = emptyList()): AssistantReply {
        val client = requireBackend()
        client.requireUserId()
        val response = client.functions.invoke("ask-assistant", body = buildJsonObject {
            put("question", question)
            put("history", Json.encodeToJsonElement(history))
        })
        return Json { ignoreUnknownKeys = true }
            .decodeFromString<AssistantReply>(response.bodyAsText())
            .also { require(it.answer.isNotBlank()) { "The assistant returned an empty reply." } }
    }
}
