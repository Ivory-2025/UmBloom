package com.umbloom.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.profile.ProfileRecord
import com.umbloom.app.data.profile.ProfileRepository
import com.umbloom.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionUiState(
    val isLoggedIn: Boolean = false,
    /** True until Supabase has finished restoring (or not finding) a saved session. */
    val isRestoringSession: Boolean = true,
    /** True when the signed-in user has no username / faculty / college saved yet. */
    val needsOnboarding: Boolean = false,
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val faculty: String = "",
    val residentialCollege: String = "",
    val hasSeenIntro: Boolean = false,
    val level: Int = 1,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Non-error notices, e.g. "check your email to verify your account". */
    val infoMessage: String? = null
)

/**
 * Session state backed by a real Supabase Auth session.
 *
 * The session is stored and restored by supabase-kt, so the user stays signed in after the
 * app restarts. [SessionUiState.isLoggedIn] is only true when Supabase reports an
 * authenticated session, which is what BackendData.requireUserId() needs.
 */
class SessionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SessionUiState())
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    private val profileRepository = ProfileRepository()

    init {
        observeSession()
    }

    // ---------------------------------------------------------------- session

    private fun observeSession() {
        val client = SupabaseClientProvider.client
        if (client == null) {
            _uiState.update {
                it.copy(
                    isRestoringSession = false,
                    errorMessage = "Supabase is not configured. Add SUPABASE_URL and " +
                            "SUPABASE_ANON_KEY to local.properties, then rebuild."
                )
            }
            return
        }

        viewModelScope.launch {
            client.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val user = status.session.user
                        val id = user?.id.orEmpty()
                        val email = user?.email.orEmpty()
                        loadProfile(id, email)
                    }
                    is SessionStatus.Initializing -> {
                        // Also emitted each time the app goes to the background. Keep the current
                        // screen for a signed-in user; only show "restoring" on a cold start.
                        _uiState.update { it.copy(isRestoringSession = !it.isLoggedIn) }
                    }
                    is SessionStatus.RefreshFailure -> {
                        // Usually no internet while the token refreshes. Keep the user signed in;
                        // supabase-kt retries the refresh by itself when the connection is back.
                        _uiState.update { it.copy(isRestoringSession = false) }
                    }
                    else -> {
                        // NotAuthenticated: never signed in, or signed out.
                        _uiState.value = SessionUiState(
                            isRestoringSession = false,
                            infoMessage = _uiState.value.infoMessage,
                            errorMessage = _uiState.value.errorMessage
                        )
                    }
                }
            }
        }
    }

    /** Loads the profile row, then marks the user as logged in so navigation lands correctly. */
    private suspend fun loadProfile(userId: String, email: String) {
        var name = ""
        var faculty = ""
        var college = ""
        var needsOnboarding = true
        try {
            val profile = profileRepository.load()
            name = profile.nickname.orEmpty().ifBlank { _uiState.value.userName }
            faculty = profile.faculty.orEmpty()
            college = profile.residentialCollege.orEmpty()
            needsOnboarding = name.isBlank() || faculty.isBlank() || college.isBlank()
        } catch (e: NoSuchElementException) {
            // No profile row yet: onboarding creates it.
            needsOnboarding = true
        } catch (e: Exception) {
            // The profile could not be read, usually because there is no internet. Keep what is
            // already loaded, and never send an existing user back to onboarding for this.
            val current = _uiState.value
            val sameUser = current.isLoggedIn && current.userId == userId
            name = current.userName
            faculty = if (sameUser) current.faculty else ""
            college = if (sameUser) current.residentialCollege else ""
            needsOnboarding = sameUser && current.needsOnboarding
        }

        _uiState.update {
            it.copy(
                isLoggedIn = true,
                isRestoringSession = false,
                needsOnboarding = needsOnboarding,
                userId = userId,
                userEmail = email,
                userName = name,
                faculty = faculty,
                residentialCollege = college,
                isLoading = false,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    // ------------------------------------------------------------------- login

    fun loginWithEmail(email: String, pass: String) {
        val trimmedEmail = email.trim().lowercase()
        if (!trimmedEmail.contains("@") || pass.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Please enter your UM email and password.", infoMessage = null)
            }
            return
        }
        val client = SupabaseClientProvider.client ?: run {
            _uiState.update { it.copy(errorMessage = "Supabase is not configured.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                client.auth.signInWith(Email) {
                    this.email = trimmedEmail
                    this.password = pass
                }
                // Success: sessionStatus emits Authenticated, which loads the profile and
                // flips isLoggedIn. Navigation reacts to that.
                _uiState.update { it.copy(isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = friendlyAuthError(e)) }
            }
        }
    }

    // ----------------------------------------------------------------- sign up

    fun signUp(
        fullName: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim().lowercase()
        val domain = trimmedEmail.substringAfter("@", "")

        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your full name.") }
            return
        }
        // Checked here for fast feedback. The database must enforce the same rule too.
        if (domain !in UM_DOMAINS) {
            _uiState.update {
                it.copy(errorMessage = "Please use your @siswa.um.edu.my or @um.edu.my email.")
            }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
            return
        }
        val client = SupabaseClientProvider.client ?: run {
            _uiState.update { it.copy(errorMessage = "Supabase is not configured.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                client.auth.signUpWith(Email) {
                    this.email = trimmedEmail
                    this.password = password
                }

                if (client.auth.currentSessionOrNull() != null) {
                    // Email confirmation is switched off: Supabase signed the user in already.
                    // sessionStatus will move the user on; keep the name for onboarding.
                    _uiState.update { it.copy(isLoading = false, userName = trimmedName) }
                } else {
                    // Email confirmation is on: the user must open the link in the email first.
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = "Account created. Check your UM inbox and open the " +
                                    "verification link, then sign in."
                        )
                    }
                    onSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = friendlyAuthError(e)) }
            }
        }
    }

    // ---------------------------------------------------------- password reset

    fun sendPasswordReset(email: String) {
        val trimmedEmail = email.trim().lowercase()
        if (!trimmedEmail.contains("@")) {
            _uiState.update {
                it.copy(errorMessage = "Enter your email above first, then tap Forgot password.", infoMessage = null)
            }
            return
        }
        val client = SupabaseClientProvider.client ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                client.auth.resetPasswordForEmail(trimmedEmail)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "If that email is registered, a reset link has been sent."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = friendlyAuthError(e)) }
            }
        }
    }

    // -------------------------------------------------------------- onboarding

    /**
     * Saves username, faculty and college to the profiles row (creating it if the signup
     * trigger has not). The local state updates immediately so the UI does not wait.
     */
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
                needsOnboarding = false,
                level = 1,
                hasSeenIntro = false,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                profileRepository.upsert(
                    ProfileRecord(
                        nickname = trimmedName,
                        faculty = faculty.trim(),
                        residentialCollege = residentialCollege.trim()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Your profile could not be saved: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    /** Called by ProfileScreen after it has saved through ProfileRepository. */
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

    fun finishIntro() {
        _uiState.update { it.copy(hasSeenIntro = true) }
    }

    // ------------------------------------------------------------------ logout

    fun logout() {
        val client = SupabaseClientProvider.client
        viewModelScope.launch {
            try {
                client?.auth?.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Even if the server call fails, make sure the app is signed out locally.
                _uiState.value = SessionUiState(isRestoringSession = false)
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    // ----------------------------------------------------------------- helpers

    private fun friendlyAuthError(e: Exception): String {
        val raw = (e.message ?: "").lowercase()
        return when {
            "invalid login credentials" in raw -> "Wrong email or password."
            "email not confirmed" in raw -> "Please verify your email first. Check your inbox for the link."
            "already registered" in raw || "already been registered" in raw ->
                "This email is already registered. Try signing in."
            "rate limit" in raw || "too many" in raw ->
                "Too many attempts. Please wait a minute and try again."
            "password" in raw && ("weak" in raw || "at least" in raw) ->
                "That password is too weak. Use at least 6 characters."
            "unable to resolve host" in raw || "timeout" in raw || "failed to connect" in raw ||
                    "network" in raw -> "No connection to the server. Check your internet and try again."
            raw.isBlank() -> "Something went wrong. Please try again."
            else -> e.message ?: "Something went wrong. Please try again."
        }
    }

    private companion object {
        val UM_DOMAINS = listOf("siswa.um.edu.my", "um.edu.my")
    }
}
