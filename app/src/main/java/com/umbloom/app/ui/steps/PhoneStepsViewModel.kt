package com.umbloom.app.ui.steps

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.location.MALAYSIA
import com.umbloom.app.data.location.PhoneStepsSource
import com.umbloom.app.data.steps.PhoneStepsReceipt
import com.umbloom.app.data.steps.PhoneStepsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface PhoneStepsState {
    data object Loading : PhoneStepsState
    /** Google Play services is missing or too old. */
    data object Unavailable : PhoneStepsState
    data object NeedsPermission : PhoneStepsState
    data class Counting(val today: Int, val saved: Boolean) : PhoneStepsState
}

/** Reads the steps the phone counted while the app was closed, and saves them. */
class PhoneStepsViewModel(app: Application) : AndroidViewModel(app) {
    private val source = PhoneStepsSource(app)
    private val repository = PhoneStepsRepository()
    private var job: Job? = null
    private var syncedUser: String? = null

    var state by mutableStateOf<PhoneStepsState>(PhoneStepsState.Loading)
        private set

    /** Missions, badges and plants from the last save, until the user closes the popup. */
    var reward by mutableStateOf<PhoneStepsReceipt?>(null)
        private set

    /** Runs each time the app is opened. [onSaved] reloads the pages that show the steps. */
    fun sync(userId: String?, onSaved: () -> Unit) {
        if (userId != syncedUser) {
            // Another user signed in on this phone: drop the previous user's numbers
            job?.cancel()
            state = PhoneStepsState.Loading
            reward = null
            syncedUser = userId
        }
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            if (!source.isAvailable) {
                state = PhoneStepsState.Unavailable
                return@launch
            }
            if (!source.hasPermission) {
                state = PhoneStepsState.NeedsPermission
                return@launch
            }
            var today = 0
            try {
                val days = source.read()
                today = days[LocalDate.now(MALAYSIA)] ?: 0
                val receipt = repository.save(days)
                state = PhoneStepsState.Counting(receipt.stepsToday, saved = true)
                if (receipt.hasReward) reward = receipt
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // For example no internet. The phone keeps the steps, so the next opening sends them.
                state = PhoneStepsState.Counting(today, saved = false)
            }
        }
    }

    fun closeReward() {
        reward = null
    }
}
