package com.umbloom.app.data.garden

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import com.umbloom.app.domain.Spot
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class PlantInfo(
    val code: String,
    val name: String,
    @SerialName("required_level") val requiredLevel: Int,
    /** Set for plants unlocked by this many steps in one day instead of by level. */
    @SerialName("required_steps") val requiredSteps: Int? = null
)
@Serializable
data class OwnedPlant(
    @SerialName("plant_code") val code: String,
    @SerialName("pos_x") val x: Float? = null,
    @SerialName("pos_y") val y: Float? = null,
    @SerialName("water_count") val waterCount: Int = 0,
    @SerialName("last_watered_on") val lastWateredOn: String? = null
) {
    /** Null while the plant is not in the garden. */
    val spot: Spot? get() = if (x != null && y != null) Spot(x, y) else null
}
@Serializable
data class BadgeInfo(val code: String, val name: String, val description: String)
@Serializable
private data class OwnedBadge(@SerialName("badge_code") val code: String)

data class GardenData(
    val plants: List<PlantInfo>,
    val owned: List<OwnedPlant>,
    /** Every badge in the app; [earnedBadges] holds the codes this user has. */
    val badges: List<BadgeInfo>,
    val earnedBadges: Set<String>
)

interface GardenRepository {
    suspend fun load(): GardenData

    /** Moves a plant, or takes it out of the garden when [spot] is null. */
    suspend fun place(code: String, spot: Spot?)

    /** Returns how many times the plant has been watered now. */
    suspend fun water(code: String): Int
}

class SupabaseGardenRepository : GardenRepository {
    override suspend fun load(): GardenData {
        val client = requireBackend()
        val id = client.requireUserId()
        val plants = client.postgrest["plants"].select(
            columns = Columns.list("code", "name", "required_level", "required_steps")
        ).decodeList<PlantInfo>()
        val owned = client.postgrest["user_plants"].select(
            columns = Columns.list("plant_code", "pos_x", "pos_y", "water_count", "last_watered_on")
        ) { filter { eq("user_id", id) } }.decodeList<OwnedPlant>()
        val badgeCodes = client.postgrest["user_badges"].select(
            columns = Columns.list("badge_code")
        ) { filter { eq("user_id", id) } }.decodeList<OwnedBadge>().map { it.code }.toSet()
        val badges = client.postgrest["badges"].select(
            columns = Columns.list("code", "name", "description")
        ).decodeList<BadgeInfo>()
        return GardenData(plants, owned, badges, badgeCodes)
    }

    override suspend fun place(code: String, spot: Spot?) {
        val client = requireBackend()
        client.requireUserId()
        client.postgrest.rpc("place_plant", buildJsonObject {
            put("p_plant_code", code)
            put("p_x", spot?.x)
            put("p_y", spot?.y)
        })
    }

    override suspend fun water(code: String): Int {
        val client = requireBackend()
        client.requireUserId()
        return client.postgrest.rpc("water_plant", buildJsonObject { put("p_plant_code", code) })
            .decodeAs<Int>()
    }
}
