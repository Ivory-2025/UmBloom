package com.umbloom.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val isLoggedIn: Boolean = true, // Default to logged in for dev convenience
    val userId: String = "user_default",
    val userEmail: String = "xinrou.architect@siswa.um.edu.my",
    val userName: String = "Xin Rou",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class SessionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SessionUiState())
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    fun loginAsGuest() {
        _uiState.update {
            it.copy(
                isLoggedIn = true,
                userId = "guest_user",
                userEmail = "guest@siswa.um.edu.my",
                userName = "Guest Student"
            )
        }
    }

    fun loginWithEmail(email: String, pass: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            delay(500) // Simulate auth network call
            if (email.contains("@")) {
                val name = email.substringBefore("@").replace(".", " ").capitalizeWords()
                _uiState.update {
                    it.copy(
                        isLoggedIn = true,
                        userId = "user_${email.hashCode()}",
                        userEmail = email,
                        userName = name,
                        isLoading = false
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Please enter a valid UM email address."
                    )
                }
            }
        }
    }

    fun logout() {
        _uiState.update {
            it.copy(
                isLoggedIn = false,
                userId = "",
                userEmail = "",
                userName = ""
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun String.capitalizeWords(): String {
        return split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }
}
