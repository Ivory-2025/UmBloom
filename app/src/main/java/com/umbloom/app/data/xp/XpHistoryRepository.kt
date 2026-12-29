package com.umbloom.app.data.xp

import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import com.umbloom.app.data.stats.StatsRepository
import com.umbloom.app.data.stats.StatsRepositoryProvider
import com.umbloom.app.domain.XpHistory
import com.umbloom.app.domain.XpMission
import com.umbloom.app.domain.XpTrip
import com.umbloom.app.domain.buildXpHistory
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

private const val MAX_ROWS = 500L

@Serializable
internal data class TripRow(
    val type: String,
    @SerialName("distance_m") val distanceM: Double,
    @SerialName("xp_awarded") val xpAwarded: Int,
    @SerialName("created_at") val createdAt: String
) {
    fun toTrip() = XpTrip(type, distanceM, xpAwarded, OffsetDateTime.parse(createdAt).toInstant())
}

@Serializable
internal data class CompletionRow(
    @SerialName("completed_at") val completedAt: String,
    // Null when the mission is switched off: the app may not read it then
    val missions: MissionPart? = null
) {
    @Serializable
    data class MissionPart(
        val title: String,
        val category: String,
        val unit: String,
        @SerialName("xp_reward") val xpReward: Int
    )

    fun toMission() = missions?.let {
        XpMission(it.title, it.category, it.unit, it.xpReward, OffsetDateTime.parse(completedAt).toInstant())
    }
}

interface XpHistoryRepository {
    suspend fun getHistory(): XpHistory
}

/** Reads rows that the user may already see, so it needs no change in the database. */
class SupabaseXpHistoryRepository(
    private val stats: StatsRepository = StatsRepositoryProvider.instance
) : XpHistoryRepository {

    override suspend fun getHistory(): XpHistory {
        val client = requireBackend()
        val userId = client.requireUserId()
        val trips = client.postgrest["activities"]
            .select(Columns.list("type", "distance_m", "xp_awarded", "created_at")) {
                filter {
                    eq("user_id", userId)
                    eq("accepted", true)
                }
                order("created_at", Order.DESCENDING)
                limit(MAX_ROWS)
            }.decodeList<TripRow>().map { it.toTrip() }
        val missions = client.postgrest["user_missions"]
            .select(Columns.raw("completed_at,missions(title,category,unit,xp_reward)")) {
                filter {
                    eq("user_id", userId)
                    eq("status", "completed")
                    gt("completed_at", "2000-01-01") // leaves out rows without a time
                }
                order("completed_at", Order.DESCENDING)
                limit(MAX_ROWS)
            }.decodeList<CompletionRow>().mapNotNull { it.toMission() }
        return buildXpHistory(trips, missions, stats.getStats().totalXp)
    }
}
