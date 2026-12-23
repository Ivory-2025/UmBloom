package com.umbloom.app.ui.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbloom.app.data.leaderboard.GroupEntry
import com.umbloom.app.data.leaderboard.LeaderboardEntry
import com.umbloom.app.data.leaderboard.LeaderboardRepository
import com.umbloom.app.data.leaderboard.LeaderboardRepositoryProvider
import com.umbloom.app.data.remote.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LeaderboardUiState {
    data object Loading : LeaderboardUiState
    data class Success(val entries: List<LeaderboardEntry>) : LeaderboardUiState
    data class Error(val message: String) : LeaderboardUiState
}

sealed interface GroupsUiState {
    data object Loading : GroupsUiState
    data class Success(val groups: List<GroupEntry>) : GroupsUiState
    data class Error(val message: String) : GroupsUiState
}

class LeaderboardViewModel(private val repository: LeaderboardRepository) : ViewModel() {

    private val _state = MutableStateFlow<LeaderboardUiState>(LeaderboardUiState.Loading)
    val state: StateFlow<LeaderboardUiState> = _state.asStateFlow()

    fun load() {
        if (_state.value !is LeaderboardUiState.Success) _state.value = LeaderboardUiState.Loading
        viewModelScope.launch {
            val result = repository.getLeaderboard()
            _state.value = result.getOrNull()
                ?.let { LeaderboardUiState.Success(it.sortedBy { e -> e.rank }) }
                ?: LeaderboardUiState.Error(result.exceptionOrNull().userMessage("Could not load the leaderboard"))
        }
    }

    private val _groups = MutableStateFlow<GroupsUiState>(GroupsUiState.Loading)
    val groups: StateFlow<GroupsUiState> = _groups.asStateFlow()

    fun loadGroups() {
        if (_groups.value !is GroupsUiState.Success) _groups.value = GroupsUiState.Loading
        viewModelScope.launch {
            val result = repository.getGroups()
            _groups.value = result.getOrNull()
                ?.let { GroupsUiState.Success(it.sortedWith(compareBy({ g -> g.rank }, { g -> g.code }))) }
                ?: GroupsUiState.Error(result.exceptionOrNull().userMessage("Could not load the leaderboard"))
        }
    }

    companion object {
        fun factory(repository: LeaderboardRepository = LeaderboardRepositoryProvider.instance) =
            viewModelFactory { initializer { LeaderboardViewModel(repository) } }
    }
}
