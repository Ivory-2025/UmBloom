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
    val faculty: String = "",
    val residentialCollege: String = "",
    val hasSeenIntro: Boolean = false,
    val level: Int = 1,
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
    fun updateProfile(
        username: String,
        faculty: String,
        college: String
    ) {
        _uiState.update {
            it.copy(
                userName = username.trim(),
                faculty = faculty.trim(),
                residentialCollege = college.trim()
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
                        isLoggedIn = false,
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

    fun signUp(
        fullName: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            delay(500)

            val trimmedName = fullName.trim()
            val trimmedEmail = email.trim().lowercase()
            val domain = trimmedEmail.substringAfter("@", "")

            if (trimmedName.isBlank()) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Please enter your full name.")
                }
                return@launch
            }

            if (domain !in listOf("siswa.um.edu.my", "um.edu.my")) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Please use your @siswa.um.edu.my or @um.edu.my email."
                    )
                }
                return@launch
            }

            if (password.length < 6) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Password must be at least 6 characters."
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoggedIn = true,
                    userId = "user_${trimmedEmail.hashCode()}", //edit later
                    userEmail = trimmedEmail,
                    userName = "", //edit later
                    isLoading = false,
                    errorMessage = null
                )
            }
            onSuccess()
        }
    }

    fun completeOnboarding(
        userName: String,
        faculty: String,
        residentialCollege: String
    ) {
        val trimmedName = userName.trim()
        if (trimmedName.isBlank()) return

        _uiState.update {
            it.copy(
                userName = trimmedName,
                faculty = faculty.trim(),
                residentialCollege = residentialCollege.trim(),
                level = 1,
                hasSeenIntro = false,
                errorMessage = null
            )
        }
    }

    fun finishIntro() {
        _uiState.update { it.copy(hasSeenIntro = true) }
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
