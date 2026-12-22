package com.umbloom.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbloom.app.data.remote.userMessage
import com.umbloom.app.data.stats.StatsRepository
import com.umbloom.app.data.stats.StatsRepositoryProvider
import com.umbloom.app.data.stats.UserStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val stats: UserStats) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel(private val repository: StatsRepository) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun load() {
        // Keep the old numbers on screen while refreshing.
        if (_state.value !is HomeUiState.Success) _state.value = HomeUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                HomeUiState.Success(repository.getStats())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeUiState.Error(e.userMessage("Could not load your stats"))
            }
        }
    }

    companion object {
        fun factory(repository: StatsRepository = StatsRepositoryProvider.instance) =
            viewModelFactory { initializer { HomeViewModel(repository) } }
    }
}
