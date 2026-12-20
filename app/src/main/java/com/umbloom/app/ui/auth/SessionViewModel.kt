
package com.umbloom.app.ui.auth

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val LOGIN_TAG = "UMBloomLogin"
private const val INACTIVITY_TIMEOUT = 2 * 60 * 60 * 1000L
private const val SESSION_ACTIVE_KEY = "session_active"
private const val LAST_ACTIVITY_KEY = "last_activity_time"

data class SessionUiState(
    val isLoggedIn: Boolean = false,
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val faculty: String = "",
    val residentialCollege: String = "",
    val hasSeenIntro: Boolean = false,
    val level: Int = 1,
    val onboardingCompleted: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@Serializable
private data class ProfileDto(
    val id: String,
    val email: String,
    val username: String,
    val faculty: String? = null,

    @SerialName("residential_college")
    val residentialCollege: String? = null,

    val level: Int = 1,

    @SerialName("onboarding_completed")
    val onboardingCompleted: Boolean = false
)

class SessionViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = application.getSharedPreferences(
        "umbloom_preferences",
        Application.MODE_PRIVATE
    )

    private val _uiState = MutableStateFlow(SessionUiState())
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    private val supabase
        get() = SupabaseClientProvider.client
            ?: throw IllegalStateException("Supabase is not configured.")

    private var isGuestSession = false
    private var inactivityJob: Job? = null

    private val profileJson = Json {
        ignoreUnknownKeys = true
    }

    init {
        restoreSession()
    }

    // Start session activity tracking.
    private fun startTrackingSession() {
        preferences.edit()
            .putBoolean(SESSION_ACTIVE_KEY, true)
            .putLong(LAST_ACTIVITY_KEY, System.currentTimeMillis())
            .apply()
    }

    // Check whether the session has expired.
    private fun isSessionExpired(): Boolean {
        if (!preferences.getBoolean(SESSION_ACTIVE_KEY, false)) {
            startTrackingSession()
            return false
        }

        val lastActivity = preferences.getLong(
            LAST_ACTIVITY_KEY,
            0L
        )

        if (lastActivity == 0L) {
            startTrackingSession()
            return false
        }

        return System.currentTimeMillis() - lastActivity >=
                INACTIVITY_TIMEOUT
    }

    // Automatically check inactivity every 10 seconds.
    private fun startInactivityWatcher() {
        if (inactivityJob?.isActive == true) return

        inactivityJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000)

                if (!_uiState.value.isLoggedIn) continue

                if (isSessionExpired()) {
                    logout()
                    break
                }
            }
        }
    }

    // Check timeout when app returns to foreground.
    fun checkInactivityTimeout() {
        if (!_uiState.value.isLoggedIn) return

        if (isSessionExpired()) {
            logout()
        }
    }

    // Restore existing Supabase session.
    private fun restoreSession() {
        viewModelScope.launch {
            try {
                supabase.auth.sessionStatus.collect { status ->
                    when (status) {

                        SessionStatus.Initializing -> {
                            _uiState.update {
                                it.copy(isLoading = true)
                            }
                        }

                        is SessionStatus.Authenticated -> {
                            val userId = status.session.user?.id

                            if (!userId.isNullOrBlank()) {

                                if (isSessionExpired()) {
                                    logout()
                                    return@collect
                                }

                                isGuestSession = false

                                try {
                                    loadProfile(userId)

                                } catch (e: CancellationException) {
                                    throw e

                                } catch (e: Exception) {
                                    Log.e(
                                        LOGIN_TAG,
                                        "Session restoration profile loading failed",
                                        e
                                    )

                                    _uiState.update {
                                        it.copy(
                                            isLoggedIn = false,
                                            isLoading = false,
                                            errorMessage = "Unable to load your profile. Please log in again."
                                        )
                                    }
                                }

                            } else {
                                _uiState.update {
                                    it.copy(
                                        isLoggedIn = false,
                                        isLoading = false,
                                        errorMessage = "Unable to identify your account."
                                    )
                                }
                            }
                        }

                        is SessionStatus.NotAuthenticated -> {
                            isGuestSession = false

                            inactivityJob?.cancel()
                            inactivityJob = null

                            preferences.edit()
                                .putBoolean(SESSION_ACTIVE_KEY, false)
                                .remove(LAST_ACTIVITY_KEY)
                                .apply()

                            _uiState.value = SessionUiState(
                                isLoading = false
                            )
                        }

                        is SessionStatus.RefreshFailure -> {
                            Log.e(
                                LOGIN_TAG,
                                "Session refresh failed"
                            )

                            _uiState.value = SessionUiState(
                                isLoading = false,
                                errorMessage = "Your session could not be refreshed. Please log in again."
                            )
                        }
                    }
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Session restoration failed",
                    e
                )

                _uiState.update {
                    it.copy(
                        isLoggedIn = false,
                        isLoading = false,
                        errorMessage = "Unable to restore your session. Please log in again."
                    )
                }
            }
        }
    }

    // Load authenticated user's profile.
    private suspend fun loadProfile(userId: String) {
        val response = supabase
            .from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }

        val profiles =
            profileJson.decodeFromString<List<ProfileDto>>(
                response.data
            )

        val profile = profiles.firstOrNull()
            ?: throw IllegalStateException("Profile not found.")

        val hasSeenIntro = preferences.getBoolean(
            "has_seen_intro_${profile.id}",
            false
        )

        _uiState.update {
            it.copy(
                isLoggedIn = true,
                userId = profile.id,
                userEmail = profile.email,
                userName = profile.username,
                faculty = profile.faculty ?: "",
                residentialCollege = profile.residentialCollege ?: "",
                level = profile.level,
                onboardingCompleted = profile.onboardingCompleted,
                hasSeenIntro = hasSeenIntro,
                isLoading = false,
                errorMessage = null
            )
        }

        startInactivityWatcher()
    }

    // Validate UM email domain.
    private fun isUmEmail(email: String): Boolean {
        val normalizedEmail = email.trim().lowercase()

        return normalizedEmail.endsWith("@siswa.um.edu.my") ||
                normalizedEmail.endsWith("@um.edu.my")
    }

    // Login using Supabase Email + Password.
    fun loginWithEmail(
        email: String,
        pass: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    successMessage = null
                )
            }

            var loginStage = "Starting login"

            try {
                val normalizedEmail = email.trim().lowercase()

                loginStage = "Validating UM email"

                if (!isUmEmail(normalizedEmail)) {
                    throw IllegalArgumentException(
                        "Please use your UM student or staff email."
                    )
                }

                loginStage = "Supabase Authentication"

                supabase.auth.signInWith(Email) {
                    this.email = normalizedEmail
                    this.password = pass
                }

                loginStage = "Getting user session"

                val userId =
                    supabase.auth.currentUserOrNull()?.id
                        ?: throw IllegalStateException(
                            "User session not found."
                        )

                loginStage = "Loading profile"

                loadProfile(userId)

                if (_uiState.value.isLoggedIn) {
                    startTrackingSession()
                    startInactivityWatcher()
                    onSuccess()
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Login failed at: $loginStage",
                    e
                )

                _uiState.update {
                    it.copy(
                        isLoggedIn = false,
                        isLoading = false,
                        errorMessage =
                            if (e is IllegalArgumentException) {
                                e.message
                            } else {
                                "Login failed. Please check your email and password."
                            }
                    )
                }
            }
        }
    }

    // Send password reset email.
    fun sendPasswordResetEmail(email: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    successMessage = null
                )
            }

            try {
                val normalizedEmail = email.trim().lowercase()

                if (normalizedEmail.isBlank()) {
                    throw IllegalArgumentException(
                        "Please enter your UM email."
                    )
                }

                if (!isUmEmail(normalizedEmail)) {
                    throw IllegalArgumentException(
                        "Please use your UM student or staff email."
                    )
                }

                supabase.auth.resetPasswordForEmail(
                    email = normalizedEmail
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "If your account exists, a password reset email will be sent."
                    )
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message
                    )
                }

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Password reset request failed",
                    e
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unable to send reset email. Please try again."
                    )
                }
            }
        }
    }

    // Register a new UM student/staff account.
    fun signUp(
        fullName: String,
        email: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    successMessage = null
                )
            }

            try {
                val normalizedEmail = email.trim().lowercase()
                val normalizedName = fullName.trim()

                if (normalizedName.isBlank()) {
                    throw IllegalArgumentException(
                        "Please enter your full name."
                    )
                }

                if (!isUmEmail(normalizedEmail)) {
                    throw IllegalArgumentException(
                        "Please use your UM student or staff email."
                    )
                }

                if (password.length < 6) {
                    throw IllegalArgumentException(
                        "Password must contain at least 6 characters."
                    )
                }

                supabase.auth.signUpWith(Email) {
                    this.email = normalizedEmail
                    this.password = password

                    this.data = buildJsonObject {
                        put("full_name", normalizedName)
                    }
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Registration successful! Please check your UM email to confirm your account."
                    )
                }

                onSuccess()

            } catch (e: CancellationException) {
                throw e

            } catch (e: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message
                    )
                }

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Registration failed",
                    e
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Registration failed. Please try again."
                    )
                }
            }
        }
    }

    // Local guest session for development/testing only.
    fun loginAsGuest() {
        isGuestSession = true

        startTrackingSession()

        _uiState.value = SessionUiState(
            isLoggedIn = true,
            userId = "guest_user",
            userEmail = "guest@umbloom.local",
            userName = "Guest",
            isLoading = false,
            onboardingCompleted = true,
            hasSeenIntro = preferences.getBoolean(
                "has_seen_intro_guest_user",
                false
            )
        )

        startInactivityWatcher()
    }

    // Save onboarding information to Supabase.
    fun completeOnboarding(
        userName: String,
        faculty: String,
        residentialCollege: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null
                )
            }

            try {
                val userId = _uiState.value.userId

                if (userId.isBlank() || isGuestSession) {
                    throw IllegalStateException(
                        "A valid UM account is required to complete onboarding."
                    )
                }

                supabase
                    .from("profiles")
                    .update({
                        set("username", userName.trim())
                        set("faculty", faculty)
                        set("residential_college", residentialCollege)
                        set("onboarding_completed", true)
                    }) {
                        filter {
                            eq("id", userId)
                        }
                    }

                _uiState.update {
                    it.copy(
                        userName = userName.trim(),
                        faculty = faculty,
                        residentialCollege = residentialCollege,
                        onboardingCompleted = true,
                        isLoading = false,
                        errorMessage = null
                    )
                }

                onSuccess()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Onboarding update failed",
                    e
                )

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unable to save onboarding information. Please try again."
                    )
                }
            }
        }
    }


    // Update profile details in Supabase Database.
    fun updateProfile(
        userName: String,
        faculty: String,
        residentialCollege: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val userId = _uiState.value.userId

                // Check whether the user has a valid Supabase account.
                if (userId.isBlank() || isGuestSession) {
                    throw IllegalStateException(
                        "A valid UM account is required to update your profile."
                    )
                }

                // Validate input.
                val normalizedName = userName.trim()
                val normalizedFaculty = faculty.trim()
                val normalizedCollege = residentialCollege.trim()

                if (
                    normalizedName.isBlank() ||
                    normalizedFaculty.isBlank() ||
                    normalizedCollege.isBlank()
                ) {
                    throw IllegalArgumentException(
                        "Please fill in all profile fields."
                    )
                }

                // Update the current user's profile in Supabase.
                supabase
                    .from("profiles")
                    .update({
                        set("username", normalizedName)
                        set("faculty", normalizedFaculty)
                        set("residential_college", normalizedCollege)
                    }) {
                        filter {
                            eq("id", userId)
                        }
                    }

                // Reload the profile from Supabase to verify the saved values.
                loadProfile(userId)

                val updatedProfile = _uiState.value

                if (
                    updatedProfile.userName != normalizedName ||
                    updatedProfile.faculty != normalizedFaculty ||
                    updatedProfile.residentialCollege != normalizedCollege
                ) {
                    throw IllegalStateException(
                        "Profile changes could not be verified in the database."
                    )
                }

                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        successMessage = "Profile updated successfully!"
                    )
                }

                // Notify ProfileScreen only after successful database verification.
                onSuccess()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Profile update failed",
                    e
                )

                val error = when (e) {
                    is IllegalArgumentException,
                    is IllegalStateException -> e.message
                        ?: "Unable to update profile."

                    else -> "Unable to update profile. Please try again."
                }

                _uiState.update {
                    it.copy(
                        errorMessage = error,
                        successMessage = null
                    )
                }

                onFailure(error)
            }
        }
    }

    // Mark introduction as completed.
    fun finishIntro() {
        val userId = _uiState.value.userId

        if (userId.isNotBlank()) {
            preferences.edit()
                .putBoolean("has_seen_intro_$userId", true)
                .apply()
        }

        _uiState.update {
            it.copy(hasSeenIntro = true)
        }
    }

    // Logout.
    fun logout() {
        inactivityJob?.cancel()
        inactivityJob = null

        preferences.edit()
            .putBoolean(SESSION_ACTIVE_KEY, false)
            .remove(LAST_ACTIVITY_KEY)
            .apply()

        val wasGuest = isGuestSession

        viewModelScope.launch {
            try {
                if (!wasGuest) {
                    supabase.auth.signOut()
                }

                isGuestSession = false

                _uiState.value = SessionUiState(
                    isLoading = false
                )

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    LOGIN_TAG,
                    "Logout failed",
                    e
                )

                _uiState.value = SessionUiState(
                    isLoading = false,
                    errorMessage = "Logout failed."
                )
            }
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }

    fun clearSuccess() {
        _uiState.update {
            it.copy(successMessage = null)
        }
    }
}
