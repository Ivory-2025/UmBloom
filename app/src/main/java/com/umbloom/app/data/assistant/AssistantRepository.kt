package com.umbloom.app.data.assistant

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class AssistantReply(val answer: String)

class AssistantRepository {
    suspend fun ask(question: String): String {
        val client = requireBackend()
        client.requireUserId()
        val response = client.functions.invoke("ask-assistant", body = buildJsonObject {
            put("question", question)
        })
        return Json { ignoreUnknownKeys = true }
            .decodeFromString<AssistantReply>(response.bodyAsText()).answer
            .also { require(it.isNotBlank()) { "The assistant returned an empty reply." } }
    }
}
