package com.umbloom.app.data.profile

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileRecord(
    @SerialName("username") val nickname: String? = null,
    val faculty: String? = null,
    @SerialName("residential_college") val residentialCollege: String? = null
)

class ProfileRepository {
    suspend fun load(): ProfileRecord {
        val client = requireBackend()
        val id = client.requireUserId()
        return client.postgrest["profiles"].select(
            columns = Columns.list("username", "faculty", "residential_college")
        ) { filter { eq("id", id) } }.decodeSingle()
    }

    suspend fun save(profile: ProfileRecord): ProfileRecord {
        val client = requireBackend()
        val id = client.requireUserId()
        return client.postgrest["profiles"].update(profile) {
            filter { eq("id", id) }
            select(columns = Columns.list("username", "faculty", "residential_college"))
        }.decodeSingle()
    }
}
