package com.umbloom.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Task
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object SignUp : Screen("signup")
    object Onboarding : Screen("onboarding")
    object Home : Screen("home")
    object CampusMap : Screen("campus_map")
    object Tracking : Screen("tracking")
    object ShuttleCheckIn : Screen("shuttle_checkin")
    object Profile : Screen("profile")
    object MissionTracking : Screen("mission_tracking/{missionId}") {
        fun createRoute(missionId: String) =
            "mission_tracking/${android.net.Uri.encode(missionId)}"
    }
    object Missions : Screen("missions")
    object MyGarden : Screen("my_garden")
    object Leaderboard : Screen("leaderboard")
    object AIAssistant : Screen("ai_assistant")
    object MissionDetail : Screen("mission_detail/{missionId}") {
        fun createRoute(missionId: String) = "mission_detail/$missionId"
    }
}

data class BottomNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector
)

// Core gameplay loop only: 4 tabs keeps labels readable and thumb-friendly.
val bottomNavItems = listOf(
    BottomNavItem(Screen.Home.route, "Home", Icons.Default.Home),
    BottomNavItem(Screen.CampusMap.route, "Map", Icons.Default.Map),
    BottomNavItem(Screen.Missions.route, "Missions", Icons.Default.Task),
    BottomNavItem(Screen.MyGarden.route, "Garden", Icons.Default.LocalFlorist)
)

// Secondary destinations live in the top bar (Ranks, Profile, AI Help) instead of the bottom bar.
val secondaryRoutes = listOf(
    Screen.Leaderboard.route,
    Screen.Profile.route
)
