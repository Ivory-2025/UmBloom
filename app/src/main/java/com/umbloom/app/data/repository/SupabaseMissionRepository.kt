package com.umbloom.app.data.repository

import android.util.Log
import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseMissionRepository(
    private val fallbackRepository: MissionRepository = FakeMissionRepository()
) : MissionRepository {

    private val tag = "MissionRepo"
    private val client get() = SupabaseClientProvider.client

    override suspend fun getMissions(): Result<List<Mission>> {
        val supabase = client
        if (supabase == null) {
            Log.d(tag, "SupabaseClient is null (keys missing or blank in local.properties). Using FakeMissionRepository fallback.")
            return fallbackRepository.getMissions()
        }

        return runCatching {
            Log.d(tag, "Attempting to fetch missions from Supabase remote database...")
            supabase.postgrest["missions"]
                .select()
                .decodeList<Mission>()
        }.onSuccess { missions ->
            Log.d(tag, "Successfully loaded ${missions.size} missions directly from Supabase remote database!")
        }.onFailure { ex ->
            Log.w(tag, "Failed to fetch missions from Supabase (${ex.message}). Falling back to FakeMissionRepository.", ex)
        }.recoverCatching {
            fallbackRepository.getMissions().getOrThrow()
        }
    }

    override suspend fun getUserMissions(userId: String): Result<List<UserMission>> {
        val supabase = client
        if (supabase == null) {
            Log.d(tag, "SupabaseClient is null. Using FakeMissionRepository for user missions fallback.")
            return fallbackRepository.getUserMissions(userId)
        }

        return runCatching {
            Log.d(tag, "Attempting to fetch user_missions from Supabase for user '$userId'...")
            supabase.postgrest["user_missions"]
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<UserMission>()
        }.onSuccess { list ->
            Log.d(tag, "Successfully loaded ${list.size} user_missions from Supabase!")
        }.onFailure { ex ->
            Log.w(tag, "Failed to fetch user_missions from Supabase (${ex.message}). Falling back to FakeMissionRepository.", ex)
        }.recoverCatching {
            fallbackRepository.getUserMissions(userId).getOrThrow()
        }
    }

    override suspend fun startMission(userId: String, missionId: String): Result<UserMission> {
        val supabase = client
        if (supabase == null) {
            Log.d(tag, "SupabaseClient is null. Starting mission in FakeMissionRepository.")
            return fallbackRepository.startMission(userId, missionId)
        }

        return runCatching {
            Log.d(tag, "Executing start_mission RPC on Supabase for mission '$missionId'...")
            val params = buildJsonObject {
                put("p_mission_id", missionId)
            }
            supabase.postgrest.rpc("start_mission", params)
                .decodeSingle<UserMission>()
        }.onSuccess { userMission ->
            Log.d(tag, "Successfully started mission on Supabase! New user_mission ID: ${userMission.id}")
        }.onFailure { ex ->
            Log.w(tag, "Failed to start mission on Supabase (${ex.message}). Falling back to FakeMissionRepository.", ex)
        }.recoverCatching {
            fallbackRepository.startMission(userId, missionId).getOrThrow()
        }
    }

    override fun getUserStreak(userId: String): Flow<Int> {
        return fallbackRepository.getUserStreak(userId)
    }
}
