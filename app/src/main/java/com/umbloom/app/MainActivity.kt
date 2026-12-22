package com.umbloom.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.umbloom.app.ui.auth.NewPasswordScreen
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.navigation.AppNavigation
import com.umbloom.app.ui.theme.UMbloomTheme

class MainActivity : ComponentActivity() {

    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Use an email link once: not again after a rotation or when reopened from Recents.
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromRecents) openAuthLink(intent)

        enableEdgeToEdge()
        setContent {
            UMbloomTheme {
                val session by sessionViewModel.uiState.collectAsState()
                if (session.isLoggedIn && session.needsNewPassword) {
                    NewPasswordScreen(sessionViewModel)
                } else {
                    AppNavigation(sessionViewModel = sessionViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openAuthLink(intent)
    }

    override fun onResume() {
        super.onResume()
        sessionViewModel.checkInactivity()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        sessionViewModel.onUserActivity()
    }

    private fun openAuthLink(intent: Intent) {
        val link = intent.data ?: return
        if (link.scheme == "umbloom" && link.host == "auth-callback") {
            sessionViewModel.handleAuthLink(link.toString())
        }
    }
}
