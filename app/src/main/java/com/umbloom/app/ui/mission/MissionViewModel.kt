package com.umbloom.app.ui.mission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.model.Mission
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.data.model.MissionCycle
import com.umbloom.app.data.model.UserMission
import com.umbloom.app.data.remote.asUserMessage
import com.umbloom.app.data.remote.userMessage
import com.umbloom.app.data.repository.FakeMissionRepository
import com.umbloom.app.data.repository.MissionRepository
import com.umbloom.app.data.repository.SupabaseMissionRepository
import com.umbloom.app.domain.currentUserMissions
import com.umbloom.app.domain.withStreakProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MissionUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val missions: List<Mission> = emptyList(),
    val userMissions: Map<String, UserMission> = emptyMap(),
    val streakDays: Int = 0,
    val selectedCategory: MissionCategory? = null,
    val selectedCycle: MissionCycle? = null,
    val selectedMission: Mission? = null,
    val startingMissionId: String? = null,
    val actionMessage: String? = null
)

class MissionViewModel(
    private val repository: MissionRepository = SupabaseMissionRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MissionUiState())
    val uiState: StateFlow<MissionUiState> = _uiState.asStateFlow()

    /** Called when a user signs in: drops the previous user's data and loads this user's. */
    fun onSignedIn() {
        _uiState.value = MissionUiState()
        loadMissions()
    }

    fun loadMissions(userId: String = "user_default") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val missionsRes = repository.getMissions()
            val userMissionsRes = repository.getUserMissions(userId)

            if (missionsRes.isSuccess && userMissionsRes.isSuccess) {
                val missions = missionsRes.getOrDefault(emptyList())
                val userMissionsList = userMissionsRes.getOrDefault(emptyList())
                val userMissionsMap = currentUserMissions(missions, userMissionsList)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        missions = missions,
                        userMissions = withStreakProgress(userMissionsMap, missions, it.streakDays)
                    )
                }
                loadStreak(userId)
            } else {
                val err = missionsRes.exceptionOrNull()?.message
                    ?: userMissionsRes.exceptionOrNull()?.message
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.asUserMessage("Failed to load missions")
                    )
                }
            }
        }
    }

    /** Runs after every load, so the streak is up to date after a new activity. */
    private fun loadStreak(userId: String) {
        viewModelScope.launch {
            repository.getUserStreak(userId).collect { streak ->
                _uiState.update {
                    it.copy(
                        streakDays = streak,
                        userMissions = withStreakProgress(it.userMissions, it.missions, streak)
                    )
                }
            }
        }
    }

    fun setCategoryFilter(category: MissionCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setCycleFilter(cycle: MissionCycle?) {
        _uiState.update { it.copy(selectedCycle = cycle) }
    }

    fun selectMission(missionId: String) {
        val mission = _uiState.value.missions.find { it.id == missionId }
        _uiState.update { it.copy(selectedMission = mission) }
    }

    fun startMission(
        userId: String = "user_default",
        missionId: String,
        onStarted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(startingMissionId = missionId, errorMessage = null, actionMessage = null) }
            val result = repository.startMission(userId, missionId)
            if (result.isSuccess) {
                val newUM = result.getOrThrow()
                _uiState.update { current ->
                    val updatedUserMissions = current.userMissions.toMutableMap()
                    updatedUserMissions[missionId] = newUM
                    current.copy(
                        startingMissionId = null,
                        userMissions = updatedUserMissions,
                        actionMessage = "Mission '${newUM.mission?.title ?: "Eco Task"}' started successfully!"
                    )
                }
                onStarted()
            } else {
                val err = result.exceptionOrNull().userMessage("Failed to start mission")
                _uiState.update {
                    it.copy(
                        startingMissionId = null,
                        errorMessage = err
                    )
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }
}
