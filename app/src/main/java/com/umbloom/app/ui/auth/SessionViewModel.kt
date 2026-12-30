package com.umbloom.app.ui.auth

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.umbloom.app.data.profile.ProfileLook
import com.umbloom.app.data.profile.ProfileRecord
import com.umbloom.app.data.profile.ProfileRepository
import com.umbloom.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.parseSessionFromFragment
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class SessionUiState(
    val isLoggedIn: Boolean = false,
    /** True until Supabase has finished restoring (or not finding) a saved session. */
    val isRestoringSession: Boolean = true,
    /** True when the signed-in user has no username / faculty / college saved yet. */
    val needsOnboarding: Boolean = false,
    /** True after a password-reset link was opened, until a new password is saved. */
    val needsNewPassword: Boolean = false,
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val faculty: String = "",
    val residentialCollege: String = "",
    /** Codes of the built-in picture and header. Empty means the default ones. */
    val avatar: String = "",
    val headerStyle: String = "",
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
 *
 * A user who does not touch the app for two hours is signed out (see [InactivityTimeout]).
 */
class SessionViewModel(application: Application) : AndroidViewModel(application) {

    private val inactivity = InactivityTimeout(
        application.getSharedPreferences("umbloom_preferences", Context.MODE_PRIVATE)
    )

    private val _uiState = MutableStateFlow(SessionUiState())
    val uiState: StateFlow<SessionUiState> = _uiState.asStateFlow()

    private val profileRepository = ProfileRepository()

    init {
        observeSession()
        watchInactivity()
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
                        if (inactivity.isExpired()) {
                            signOut(TIMED_OUT_MESSAGE)
                        } else {
                            if (!_uiState.value.isLoggedIn) inactivity.touch()
                            loadProfile(status.session.user)
                        }
                    }
                    is SessionStatus.Initializing -> {
                        // supabase-kt also reports this each time the app goes to the background.
                        // Only show the loading screen when nobody is signed in yet.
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
    private suspend fun loadProfile(user: UserInfo?) {
        val userId = user?.id.orEmpty()
        val signUpName = user?.userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull.orEmpty()

        var loadError: String? = null
        val profile = try {
            profileRepository.load()
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoSuchElementException) {
            // No profile row yet: onboarding creates it.
            ProfileRecord()
        } catch (e: Exception) {
            // Usually no internet. This is not a new user, so do not send them to onboarding.
            Log.w(TAG, "Could not load the profile", e)
            loadError = "Could not load your profile. Check your internet and try again."
            null
        }

        _uiState.update {
            val needsOnboarding = if (profile == null) {
                it.needsOnboarding
            } else {
                profile.nickname.isNullOrBlank() || profile.faculty.isNullOrBlank() ||
                        profile.residentialCollege.isNullOrBlank()
            }
            it.copy(
                isLoggedIn = true,
                isRestoringSession = false,
                needsOnboarding = needsOnboarding,
                // Shown after every sign-in, but not when the app opens with a saved session
                // or when the session only refreshes.
                hasSeenIntro = if (it.isLoggedIn) it.hasSeenIntro else it.isRestoringSession && !needsOnboarding,
                userId = userId,
                userEmail = user?.email.orEmpty(),
                userName = if (profile == null) it.userName else profile.nickname.orEmpty().ifBlank { signUpName },
                faculty = if (profile == null) it.faculty else profile.faculty.orEmpty(),
                residentialCollege = if (profile == null) it.residentialCollege else profile.residentialCollege.orEmpty(),
                isLoading = false,
                errorMessage = loadError,
                infoMessage = null
            )
        }
        if (profile != null) loadLook(userId)
    }

    /** The picture and header are only decoration, so a failure keeps the default ones. */
    private fun loadLook(userId: String) {
        viewModelScope.launch {
            try {
                val look = profileRepository.loadLook()
                if (_uiState.value.userId == userId) applyLook(look)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load the profile picture", e)
            }
        }
    }

    /** Retry button on the Profile page. */
    fun reloadProfile() {
        val user = SupabaseClientProvider.client?.auth?.currentUserOrNull() ?: return
        viewModelScope.launch { loadProfile(user) }
    }

    // -------------------------------------------------------------- inactivity

    /** Called by MainActivity whenever the user touches the screen. */
    fun onUserActivity() {
        if (_uiState.value.isLoggedIn && !inactivity.isExpired()) inactivity.touch()
    }

    /** Called every minute, and by MainActivity when the app comes back to the front. */
    fun checkInactivity() {
        if (_uiState.value.isLoggedIn && inactivity.isExpired()) signOut(TIMED_OUT_MESSAGE)
    }

    private fun watchInactivity() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000)
                checkInactivity()
            }
        }
    }

    // ------------------------------------------------------------- email links

    /**
     * Signs the user in from the link in a verification or password-reset email.
     * [link] looks like umbloom://auth-callback#access_token=... or #error=...
     */
    fun handleAuthLink(link: String) {
        val client = SupabaseClientProvider.client ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                // Let the saved session load first, so it cannot replace the one from the link.
                client.auth.awaitInitialization()
                val session = client.auth.parseSessionFromFragment(link.substringAfter("#", ""))
                val user = client.auth.retrieveUser(session.accessToken)
                inactivity.touch()
                _uiState.update { it.copy(needsNewPassword = session.type == "recovery") }
                client.auth.importSession(session.copy(user = user))
                _uiState.update { it.copy(isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the link itself: it can contain the user's session.
                Log.w(TAG, "Email link could not be used: ${e.javaClass.simpleName}")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "That email link did not work or has expired. " +
                                "Try signing in, or request a new link."
                    )
                }
            }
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
                inactivity.touch()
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
                inactivity.touch()
                client.auth.signUpWith(Email) {
                    this.email = trimmedEmail
                    this.password = password
                    // Kept with the account so onboarding can fill in the name later.
                    this.data = buildJsonObject { put("full_name", trimmedName) }
                }

                if (client.auth.currentSessionOrNull() != null) {
                    // Email confirmation is switched off: Supabase signed the user in already.
                    // sessionStatus will move the user on.
                    _uiState.update { it.copy(isLoading = false) }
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
                it.copy(errorMessage = "Please enter your UM email.", infoMessage = null)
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

    /** Saves the password typed on NewPasswordScreen, then lets the user into the app. */
    fun setNewPassword(newPassword: String) {
        val client = SupabaseClientProvider.client ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                client.auth.updateUser { password = newPassword }
                _uiState.update { it.copy(isLoading = false, needsNewPassword = false) }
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
     * trigger has not). [onSuccess] runs only after the database has accepted the save.
     */
    fun completeOnboarding(
        userName: String,
        faculty: String,
        residentialCollege: String,
        onSuccess: () -> Unit
    ) {
        val record = ProfileRecord(
            nickname = userName.trim(),
            faculty = faculty.trim(),
            residentialCollege = residentialCollege.trim()
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                try {
                    profileRepository.save(record)
                } catch (e: NoSuchElementException) {
                    profileRepository.upsert(record) // no row to update yet
                }
                applyProfile(record)
                _uiState.update { it.copy(isLoading = false, needsOnboarding = false) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Onboarding could not be saved", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = profileSaveError(e)
                    )
                }
            }
        }
    }

    /** Saves the Profile page. The page shows what the database returned, not what was typed. */
    fun saveProfile(
        userName: String,
        faculty: String,
        residentialCollege: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                applyProfile(
                    profileRepository.save(
                        ProfileRecord(userName.trim(), faculty.trim(), residentialCollege.trim())
                    )
                )
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Profile could not be saved", e)
                onFailure(profileSaveError(e))
            }
        }
    }

    /** Saves the chosen built-in picture and header. */
    fun saveLook(avatar: String, header: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            try {
                applyLook(profileRepository.saveLook(ProfileLook(avatar, header)))
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Profile picture could not be saved", e)
                onFailure("Your picture could not be saved. Check your internet and try again.")
            }
        }
    }

    private fun applyLook(look: ProfileLook) {
        _uiState.update { it.copy(avatar = look.avatar, headerStyle = look.header) }
    }

    private fun applyProfile(profile: ProfileRecord) {
        _uiState.update {
            it.copy(
                userName = profile.nickname.orEmpty(),
                faculty = profile.faculty.orEmpty(),
                residentialCollege = profile.residentialCollege.orEmpty(),
                errorMessage = null
            )
        }
    }

    fun finishIntro() {
        _uiState.update { it.copy(hasSeenIntro = true) }
    }

    // ------------------------------------------------------------------ logout

    fun logout() = signOut(message = null)

    /** Signs out and returns to Login, which shows [message] if there is one. */
    private fun signOut(message: String?) {
        // Leave the signed-in screens straight away; the server call can be slow.
        _uiState.value = SessionUiState(
            isRestoringSession = false,
            isLoading = true,
            infoMessage = message
        )
        val client = SupabaseClientProvider.client
        viewModelScope.launch {
            try {
                client?.auth?.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Without internet signOut() fails and keeps the saved session, which would sign
                // the user back in on the next start. Delete it from the phone ourselves.
                Log.w(TAG, "Server sign-out failed, clearing the session locally", e)
                client?.auth?.clearSession()
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    // ----------------------------------------------------------------- helpers

    /** profiles.username is unique in the database (constraint profiles_username_key). */
    private fun profileSaveError(e: Exception): String =
        if ("profiles_username_key" in e.message.orEmpty()) {
            "That username is taken. Please choose another."
        } else {
            "Your profile could not be saved. Check your internet and try again."
        }

    private fun friendlyAuthError(e: Exception): String {
        // Only the first line: the rest holds the request headers, which can include a login token.
        Log.w(TAG, "Auth request failed: ${e.message?.lineSequence()?.firstOrNull()}")
        val raw = (e.message ?: "").lowercase()
        return when {
            "invalid login credentials" in raw -> "Wrong email or password."
            "email not confirmed" in raw -> "Please verify your email first. Check your inbox for the link."
            "already registered" in raw || "already been registered" in raw ->
                "This email is already registered. Try signing in."
            "rate limit" in raw || "too many" in raw ->
                "Too many attempts. Please wait a minute and try again."
            "different from the old password" in raw ->
                "Your new password must be different from the old one."
            "password" in raw && ("weak" in raw || "at least" in raw) ->
                "That password is too weak. Use at least 6 characters."
            "unable to resolve host" in raw || "timeout" in raw || "failed to connect" in raw ||
                    "network" in raw -> "No connection to the server. Check your internet and try again."
            "error sending" in raw && "email" in raw ->
                "We couldn't send the email. Please try again later."
            "not authorized" in raw && "email" in raw ->
                "We can't send emails to this address yet."
            else -> "Something went wrong. Please try again."
        }
    }

    private companion object {
        const val TAG = "SessionViewModel"
        const val TIMED_OUT_MESSAGE = "You were signed out after 2 hours without activity."
        val UM_DOMAINS = listOf("siswa.um.edu.my", "um.edu.my")
    }
}
