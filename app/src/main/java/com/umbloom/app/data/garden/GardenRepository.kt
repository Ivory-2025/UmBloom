package com.umbloom.app.data.garden

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.add

@Serializable
data class PlantInfo(val code: String, val name: String, @SerialName("required_level") val requiredLevel: Int)
@Serializable
data class OwnedPlant(
    @SerialName("plant_code") val code: String,
    @SerialName("grid_x") val x: Int? = null,
    @SerialName("grid_y") val y: Int? = null
)
@Serializable
data class BadgeInfo(val code: String, val name: String, val description: String)
@Serializable
private data class OwnedBadge(@SerialName("badge_code") val code: String)

data class GardenData(val plants: List<PlantInfo>, val owned: List<OwnedPlant>, val badges: List<BadgeInfo>)

class GardenRepository {
    suspend fun load(): GardenData {
        val client = requireBackend()
        val id = client.requireUserId()
        val plants = client.postgrest["plants"].select(
            columns = Columns.list("code", "name", "required_level")
        ).decodeList<PlantInfo>()
        val owned = client.postgrest["user_plants"].select(
            columns = Columns.list("plant_code", "grid_x", "grid_y")
        ) { filter { eq("user_id", id) } }.decodeList<OwnedPlant>()
        val badgeCodes = client.postgrest["user_badges"].select(
            columns = Columns.list("badge_code")
        ) { filter { eq("user_id", id) } }.decodeList<OwnedBadge>().map { it.code }.toSet()
        val badges = client.postgrest["badges"].select(
            columns = Columns.list("code", "name", "description")
        ).decodeList<BadgeInfo>().filter { it.code in badgeCodes }
        return GardenData(plants, owned, badges)
    }

    suspend fun save(placed: Map<String, Pair<Int, Int>>) {
        val client = requireBackend()
        client.requireUserId()
        val layout = buildJsonArray {
            placed.forEach { (code, position) ->
                add(buildJsonObject {
                    put("plant_code", code)
                    put("grid_x", position.first)
                    put("grid_y", position.second)
                })
            }
        }
        client.postgrest.rpc("save_garden_layout", buildJsonObject { put("p_layout", layout) })
    }
}
