package com.umbloom.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbloom.app.data.commute.ClassTimeStore
import com.umbloom.app.data.commute.CommuteAdvice
import com.umbloom.app.data.commute.CommuteRepository
import com.umbloom.app.data.commute.PreferencesClassTimeStore
import com.umbloom.app.data.commute.SupabaseCommuteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

sealed interface CommuteUiState {
    data object NoClassTime : CommuteUiState
    data class Loading(val classTime: String) : CommuteUiState
    data class Ready(val advice: CommuteAdvice) : CommuteUiState
    data class Error(val classTime: String) : CommuteUiState
}

/** How long a forecast is shown before Home asks again. */
private val MAX_AGE: Duration = Duration.ofMinutes(30)

/** Old advice is not reused after 30 minutes or once the class has started. */
fun isAdviceFresh(advice: CommuteAdvice, loadedAt: Instant, now: Instant): Boolean {
    val classAt = runCatching { Instant.parse(advice.classAt) }.getOrNull() ?: return false
    return now < classAt && Duration.between(loadedAt, now) < MAX_AGE
}

class CommuteViewModel(
    private val repository: CommuteRepository,
    private val store: ClassTimeStore
) : ViewModel() {

    private val _state = MutableStateFlow<CommuteUiState>(CommuteUiState.NoClassTime)
    val state: StateFlow<CommuteUiState> = _state.asStateFlow()

    private var loadedAt: Instant = Instant.EPOCH
    private var job: Job? = null

    /** Called each time Home opens. */
    fun refresh() {
        val classTime = store.classTime ?: return
        val current = _state.value
        val upToDate = current is CommuteUiState.Loading ||
            (current is CommuteUiState.Ready && isAdviceFresh(current.advice, loadedAt, Instant.now()))
        if (!upToDate) load(classTime)
    }

    fun setClassTime(classTime: String) {
        store.classTime = classTime
        load(classTime)
    }

    private fun load(classTime: String) {
        job?.cancel()
        _state.value = CommuteUiState.Loading(classTime)
        job = viewModelScope.launch {
            _state.value = try {
                val advice = repository.getAdvice(classTime)
                loadedAt = Instant.now()
                CommuteUiState.Ready(advice)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CommuteUiState.Error(classTime)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                CommuteViewModel(
                    SupabaseCommuteRepository(),
                    PreferencesClassTimeStore(checkNotNull(this[APPLICATION_KEY]))
                )
            }
        }
    }
}
