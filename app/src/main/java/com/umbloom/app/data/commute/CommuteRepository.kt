package com.umbloom.app.data.commute

import android.content.Context
import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What the commute-advice function returns. The server picks walk or shuttle, not the app. */
@Serializable
data class CommuteAdvice(
    val suggestion: String,
    val advice: String,
    val day: String,
    @SerialName("class_time") val classTime: String,
    @SerialName("class_at") val classAt: String,
    @SerialName("rain_chance") val rainChance: Int,
    @SerialName("temperature_c") val temperatureC: Double? = null
) {
    val takeShuttle: Boolean get() = suggestion == "shuttle"
}

private val json = Json { ignoreUnknownKeys = true }

internal fun parseCommuteAdvice(body: String): CommuteAdvice = json.decodeFromString(body)

interface CommuteRepository {
    /** [classTime] is "HH:mm" in Malaysia time. */
    suspend fun getAdvice(classTime: String): CommuteAdvice
}

class SupabaseCommuteRepository : CommuteRepository {
    override suspend fun getAdvice(classTime: String): CommuteAdvice {
        val client = requireBackend()
        client.requireUserId()
        val response = client.functions.invoke("commute-advice", body = buildJsonObject {
            put("class_time", classTime)
        })
        return parseCommuteAdvice(response.bodyAsText())
    }
}

/** Remembers the class time on this phone. */
interface ClassTimeStore {
    var classTime: String?
}

class PreferencesClassTimeStore(context: Context) : ClassTimeStore {
    private val preferences =
        context.applicationContext.getSharedPreferences("commute", Context.MODE_PRIVATE)

    override var classTime: String?
        get() = preferences.getString("class_time", null)
        set(value) = preferences.edit().putString("class_time", value).apply()
}
