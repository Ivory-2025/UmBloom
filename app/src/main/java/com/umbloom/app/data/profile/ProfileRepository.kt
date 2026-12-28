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

/** Codes of the built-in picture and header. */
@Serializable
data class ProfileLook(
    val avatar: String,
    @SerialName("header_style") val header: String
)

@Serializable
private data class ProfileUpsert(
    val id: String,
    @SerialName("username") val nickname: String? = null,
    val faculty: String? = null,
    @SerialName("residential_college") val residentialCollege: String? = null
)

class ProfileRepository {
    /** Creates the user's profiles row if it does not exist, otherwise updates it. */
    suspend fun upsert(profile: ProfileRecord) {
        val client = requireBackend()
        val id = client.requireUserId()
        client.postgrest["profiles"].upsert(
            ProfileUpsert(id, profile.nickname, profile.faculty, profile.residentialCollege)
        )
    }

    suspend fun load(): ProfileRecord {
        val client = requireBackend()
        val id = client.requireUserId()
        return client.postgrest["profiles"].select(
            columns = Columns.list("username", "faculty", "residential_college")
        ) { filter { eq("id", id) } }.decodeSingle()
    }

    /** Separate from [load], so signing in still works while the two columns are not in the database. */
    suspend fun loadLook(): ProfileLook {
        val client = requireBackend()
        val id = client.requireUserId()
        return client.postgrest["profiles"].select(
            columns = Columns.list("avatar", "header_style")
        ) { filter { eq("id", id) } }.decodeSingle()
    }

    suspend fun saveLook(look: ProfileLook): ProfileLook {
        val client = requireBackend()
        val id = client.requireUserId()
        return client.postgrest["profiles"].update(look) {
            filter { eq("id", id) }
            select(columns = Columns.list("avatar", "header_style"))
        }.decodeSingle()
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
