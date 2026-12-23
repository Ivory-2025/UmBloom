package com.umbloom.app.data.repository

import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.data.remote.requireBackend
import com.umbloom.app.data.remote.requireUserId
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseMissionRepository : MissionRepository {
    override suspend fun getMissions(): Result<List<Mission>> = resultOf {
        requireBackend().postgrest["missions"].select().decodeList<Mission>()
    }

    override suspend fun getUserMissions(userId: String): Result<List<UserMission>> = resultOf {
        val client = requireBackend()
        val id = client.requireUserId()
        client.postgrest["user_missions"].select { filter { eq("user_id", id) } }
            .decodeList<UserMission>()
    }

    override suspend fun startMission(userId: String, missionId: String): Result<UserMission> = resultOf {
        val client = requireBackend()
        client.requireUserId()
        client.postgrest.rpc("start_mission", buildJsonObject { put("p_mission_id", missionId) })
            .decodeAs<UserMission>()
    }

    override fun getUserStreak(userId: String): Flow<Int> = flow {
        val client = requireBackend()
        client.requireUserId()
        // 0 after a missed day; profiles.streak_days itself only changes on the next activity
        emit(client.postgrest.rpc("get_my_streak").decodeAs<Int>())
    }.catch { e -> if (e is CancellationException) throw e }
}

private suspend inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
