package com.umbloom.app.data.leaderboard

import android.util.Log
import com.umbloom.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One row of the leaderboard_individual view. Shows nickname, faculty and level only. */
@Serializable
data class LeaderboardEntry(
    val rank: Int,
    val nickname: String,
    val faculty: String? = null,
    val level: Int = 1,
    @SerialName("is_me") val isMe: Boolean = false
)

interface LeaderboardRepository {
    suspend fun getLeaderboard(): Result<List<LeaderboardEntry>>
}

class FakeLeaderboardRepository : LeaderboardRepository {
    override suspend fun getLeaderboard(): Result<List<LeaderboardEntry>> = Result.success(fakeEntries)

    companion object {
        private val people = listOf(
            "Aina" to "FSKTM", "Haziq" to "Engineering", "Mei Ling" to "FBEc", "Arjun" to "Science",
            "Sofea" to "FSKTM", "Daniel" to "Law", "Nurul" to "Education", "Winny" to "FSKTM",
            "Farid" to "Medicine", "Jia Wen" to "Arts and Social Sciences", "Kavin" to "Engineering",
            "Balqis" to "Science", "Ethan" to "FBEc", "Izzati" to "Built Environment",
            "Hakim" to "Languages and Linguistics", "Priya" to "Dentistry", "Zack" to "FSKTM",
            "Liyana" to "Education", "Marcus" to "Engineering", "Amirah" to "Science"
        )
        // Level goes down as the rank goes down; "Winny" (rank 8) is the signed-in user.
        val fakeEntries: List<LeaderboardEntry> = people.mapIndexed { i, (name, faculty) ->
            LeaderboardEntry(
                rank = i + 1,
                nickname = name,
                faculty = faculty,
                level = when {
                    i < 2 -> 5
                    i < 5 -> 4
                    i < 10 -> 3
                    i < 15 -> 2
                    else -> 1
                },
                isMe = name == "Winny"
            )
        }
    }
}

/** Reads the individual leaderboard from Supabase. */
class SupabaseLeaderboardRepository : LeaderboardRepository {
    override suspend fun getLeaderboard(): Result<List<LeaderboardEntry>> = try {
        val client = com.umbloom.app.data.remote.requireBackend()
        Result.success(client.postgrest["leaderboard_individual"].select().decodeList())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

object LeaderboardRepositoryProvider {
    val instance: LeaderboardRepository = SupabaseLeaderboardRepository()
}
