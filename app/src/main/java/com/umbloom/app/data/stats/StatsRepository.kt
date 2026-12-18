package com.umbloom.app.data.stats

import kotlinx.coroutines.delay

/** Shape matches the user's own profiles row: total_xp, total CO2 avoided, verified activities. */
data class UserStats(
    val totalXp: Int,
    val co2AvoidedKg: Double,
    val verifiedActivities: Int
)

interface StatsRepository {
    suspend fun getStats(): UserStats
}

class FakeStatsRepository : StatsRepository {
    override suspend fun getStats(): UserStats {
        delay(300) // pretend to load
        return UserStats(totalXp = 130, co2AvoidedKg = 1.8, verifiedActivities = 4)
    }
}

object StatsRepositoryProvider {
    // ONE-LINE SWAP: when the real tables are ready, change this to SupabaseStatsRepository(...)
    val instance: StatsRepository = FakeStatsRepository()
}
