package com.umbloom.app.ui.garden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbloom.app.data.garden.GardenData
import com.umbloom.app.data.garden.GardenRepository
import com.umbloom.app.data.garden.OwnedPlant
import com.umbloom.app.data.garden.SupabaseGardenRepository
import com.umbloom.app.data.remote.userMessage
import com.umbloom.app.domain.Spot
import com.umbloom.app.domain.freeSpot
import com.umbloom.app.domain.malaysiaToday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class GardenUiState(
    val data: GardenData? = null,
    val error: String? = null,
    /** The plant that is being watered, until the database answers. */
    val watering: String? = null
)

/** How long the watering can shows, even when the database answers faster. */
private const val POUR_MILLIS = 1400L

/** The user's plants (in the garden on Home) and badges (shown on Profile). */
class GardenViewModel(private val repository: GardenRepository) : ViewModel() {

    private val _state = MutableStateFlow(GardenUiState())
    val state: StateFlow<GardenUiState> = _state.asStateFlow()

    /** Saves run one after another, so the last place a plant was dropped is the one that stays. */
    private val saving = Mutex()

    /** Plants changed while the garden was loading. The loaded copy of these is out of date. */
    private val changedDuringLoad = mutableSetOf<String>()

    fun load() {
        _state.update { it.copy(error = null) }
        changedDuringLoad.clear()
        viewModelScope.launch {
            try {
                val loaded = repository.load()
                _state.update { state ->
                    val kept = state.data?.owned.orEmpty().filter { it.code in changedDuringLoad }
                    state.copy(data = loaded.copy(owned = loaded.owned.map { new ->
                        kept.find { it.code == new.code } ?: new
                    }))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.userMessage("Could not load your garden.")) }
            }
        }
    }

    /** Puts a plant from the list into the garden, where there is space. */
    fun add(code: String) {
        val taken = _state.value.data?.owned.orEmpty().mapNotNull { it.spot }
        move(code, freeSpot(taken))
    }

    /** Shows the plant at its new place at once, and puts it back if it cannot be saved. */
    fun move(code: String, spot: Spot?) {
        val before = _state.value.data?.owned?.find { it.code == code } ?: return
        change(code) { it.copy(x = spot?.x, y = spot?.y) }
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            try {
                saving.withLock { repository.place(code, spot) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                change(code) { if (it.spot == spot) it.copy(x = before.x, y = before.y) else it }
                _state.update { it.copy(error = e.userMessage("Could not save your garden.")) }
            }
        }
    }

    fun water(code: String) {
        if (_state.value.watering != null) return
        _state.update { it.copy(watering = code, error = null) }
        viewModelScope.launch {
            try {
                val pouring = launch { delay(POUR_MILLIS) }
                val count = saving.withLock { repository.water(code) }
                pouring.join()
                change(code) { it.copy(waterCount = count, lastWateredOn = malaysiaToday().toString()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.userMessage("Could not water your plant.")) }
            } finally {
                _state.update { it.copy(watering = null) }
            }
        }
    }

    private fun change(code: String, edit: (OwnedPlant) -> OwnedPlant) {
        changedDuringLoad += code
        _state.update { state ->
            state.copy(data = state.data?.let { data ->
                data.copy(owned = data.owned.map { if (it.code == code) edit(it) else it })
            })
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { GardenViewModel(SupabaseGardenRepository()) } }
    }
}
