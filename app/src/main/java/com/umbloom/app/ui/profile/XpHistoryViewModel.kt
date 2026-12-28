package com.umbloom.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbloom.app.data.remote.userMessage
import com.umbloom.app.data.xp.SupabaseXpHistoryRepository
import com.umbloom.app.data.xp.XpHistoryRepository
import com.umbloom.app.domain.XpHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface XpHistoryUiState {
    data object Loading : XpHistoryUiState
    data class Ready(val history: XpHistory) : XpHistoryUiState
    data class Error(val message: String) : XpHistoryUiState
}

class XpHistoryViewModel(private val repository: XpHistoryRepository) : ViewModel() {

    private val _state = MutableStateFlow<XpHistoryUiState>(XpHistoryUiState.Loading)
    val state: StateFlow<XpHistoryUiState> = _state.asStateFlow()

    fun load() {
        if (_state.value !is XpHistoryUiState.Ready) _state.value = XpHistoryUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                XpHistoryUiState.Ready(repository.getHistory())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                XpHistoryUiState.Error(e.userMessage("Could not load your XP history"))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { XpHistoryViewModel(SupabaseXpHistoryRepository()) } }
    }
}
