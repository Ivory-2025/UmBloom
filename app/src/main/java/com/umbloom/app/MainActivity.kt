
package com.umbloom.app

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.umbloom.app.data.remote.SupabaseClientProvider
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.navigation.AppNavigation
import com.umbloom.app.ui.theme.UMbloomTheme
import io.github.jan.supabase.auth.handleDeeplinks

class MainActivity : ComponentActivity() {

    private val sessionViewModel by lazy {
        ViewModelProvider(this)[SessionViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        handleAuthDeepLink(intent)

        setContent {
            UMbloomTheme {
                AppNavigation(
                    sessionViewModel = sessionViewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        handleAuthDeepLink(intent)
    }

    private fun handleAuthDeepLink(intent: Intent?) {
        if (intent?.data == null) return

        try {
            Log.d(
                "UMbloomDeepLink",
                "Received: ${intent.data}"
            )

            // Supabase Deep Link handling
            // API call needs to match the installed SDK.
        } catch (e: Exception) {
            Log.e(
                "UMbloomDeepLink",
                "Deep Link handling failed",
                e
            )
        }
    }

    // Update last activity whenever the user interacts with the app.
    override fun onUserInteraction() {
        super.onUserInteraction()

        val preferences = getSharedPreferences(
            "umbloom_preferences",
            MODE_PRIVATE
        )

        if (preferences.getBoolean("session_active", false)) {
            preferences.edit()
                .putLong(
                    "last_activity_time",
                    System.currentTimeMillis()
                )
                .apply()
        }
    }

    // Check inactivity when returning to the app.
    override fun onResume() {
        super.onResume()
        sessionViewModel.checkInactivityTimeout()
    }
}
