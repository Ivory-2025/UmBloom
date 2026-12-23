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

/** One row of the leaderboard_groups view: a faculty or a residential college. */
@Serializable
data class GroupEntry(
    val kind: String,
    val code: String,
    val rank: Int,
    val members: Int,
    /** Null for small groups, so a total never reveals one student's XP. */
    @SerialName("total_xp") val totalXp: Long? = null,
    @SerialName("is_mine") val isMine: Boolean = false
)

interface LeaderboardRepository {
    suspend fun getGroups(): Result<List<GroupEntry>>
    suspend fun getLeaderboard(): Result<List<LeaderboardEntry>>
}

class FakeLeaderboardRepository : LeaderboardRepository {
    override suspend fun getLeaderboard(): Result<List<LeaderboardEntry>> = Result.success(fakeEntries)
    override suspend fun getGroups(): Result<List<GroupEntry>> = Result.success(fakeGroups)

    companion object {
        val fakeGroups = listOf(
            GroupEntry("faculty", "FSKTM", 1, 12, 2400, isMine = true),
            GroupEntry("faculty", "FOE", 2, 8, 1650),
            GroupEntry("faculty", "FOL", 3, 1),
            GroupEntry("college", "KK8", 1, 9, 1900, isMine = true),
            GroupEntry("college", "KK12", 2, 5, 900)
        )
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

/** Reads the leaderboards from Supabase. */
class SupabaseLeaderboardRepository : LeaderboardRepository {
    override suspend fun getLeaderboard(): Result<List<LeaderboardEntry>> = try {
        val client = com.umbloom.app.data.remote.requireBackend()
        Result.success(client.postgrest["leaderboard_individual"].select().decodeList())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun getGroups(): Result<List<GroupEntry>> = try {
        val client = com.umbloom.app.data.remote.requireBackend()
        Result.success(client.postgrest["leaderboard_groups"].select().decodeList())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

object LeaderboardRepositoryProvider {
    val instance: LeaderboardRepository = SupabaseLeaderboardRepository()
}
