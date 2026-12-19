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

/** Reads the leaderboard_individual view. Falls back to fake data if Supabase is not set up or fails. */
class SupabaseLeaderboardRepository(
    private val fallback: LeaderboardRepository = FakeLeaderboardRepository()
) : LeaderboardRepository {

    private val tag = "LeaderboardRepo"

    override suspend fun getLeaderboard(): Result<List<LeaderboardEntry>> {
        val supabase = SupabaseClientProvider.client
        if (supabase == null) {
            Log.d(tag, "SupabaseClient is null (keys missing). Using fake leaderboard.")
            return fallback.getLeaderboard()
        }
        return runCatching {
            supabase.postgrest["leaderboard_individual"]
                .select()
                .decodeList<LeaderboardEntry>()
        }.onSuccess {
            Log.d(tag, "Loaded ${it.size} leaderboard rows from Supabase")
        }.onFailure {
            Log.w(tag, "Leaderboard request failed (${it.message}). Using fake leaderboard.", it)
        }.recoverCatching {
            fallback.getLeaderboard().getOrThrow()
        }
    }
}

object LeaderboardRepositoryProvider {
    val instance: LeaderboardRepository = SupabaseLeaderboardRepository()
}
