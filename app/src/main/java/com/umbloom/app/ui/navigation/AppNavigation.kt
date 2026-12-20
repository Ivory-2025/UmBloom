
package com.umbloom.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

import com.umbloom.app.ui.auth.LoginScreen
import com.umbloom.app.ui.auth.OnboardingScreen
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.auth.SignUpScreen
import com.umbloom.app.ui.home.HomeScreen
import com.umbloom.app.ui.map.MapScreen
import com.umbloom.app.ui.mission.MissionDetailScreen
import com.umbloom.app.ui.mission.MissionListScreen
import com.umbloom.app.ui.mission.MissionViewModel
import com.umbloom.app.ui.profile.ProfileScreen
import com.umbloom.app.ui.tracking.TrackingScreen
import com.umbloom.app.ui.placeholders.AIAssistantScreen
import com.umbloom.app.ui.placeholders.LeaderboardScreen
import com.umbloom.app.ui.placeholders.MyGardenScreen

import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.InactiveTab
import com.umbloom.app.ui.theme.WarmCreamBg


@Composable
fun AppNavigation(
    sessionViewModel: SessionViewModel = viewModel(),
    missionViewModel: MissionViewModel = viewModel()
) {
    val navController = rememberNavController()

    // Observe the current authentication state.
    val sessionState by sessionViewModel.uiState.collectAsState()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val mainRoutes = bottomNavItems.map { it.route }

    // Show bottom navigation only for logged-in users.
    val showBottomBar =
        sessionState.isLoggedIn && currentRoute in mainRoutes

    // Handle navigation after restoring or changing the session.
    LaunchedEffect(
        sessionState.isLoading,
        sessionState.isLoggedIn,
        sessionState.onboardingCompleted,
        currentRoute
    ) {
        if (!sessionState.isLoading) {

            val destination = when {

                // User is not logged in.
                !sessionState.isLoggedIn -> {
                    if (
                        currentRoute != Screen.Login.route &&
                        currentRoute != Screen.SignUp.route
                    ) {
                        Screen.Login.route
                    } else {
                        null
                    }
                }

                // User needs to complete onboarding.
                !sessionState.onboardingCompleted -> {
                    if (currentRoute != Screen.Onboarding.route) {
                        Screen.Onboarding.route
                    } else {
                        null
                    }
                }

                // User is logged in and onboarding is completed.
                currentRoute == Screen.Login.route ||
                        currentRoute == Screen.SignUp.route ||
                        currentRoute == Screen.Onboarding.route -> {
                    Screen.Home.route
                }

                else -> null
            }

            if (destination != null && destination != currentRoute) {
                navController.navigate(destination) {
                    popUpTo(
                        navController.graph.findStartDestination().id
                    ) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        }
    }

    Scaffold(
        containerColor = WarmCreamBg,

        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = HairlineBorder
                    )

                    NavigationBar(
                        containerColor = Color.White.copy(alpha = 0.95f),
                        tonalElevation = 0.dp
                    ) {
                        bottomNavItems.forEach { item ->

                            val selected = currentRoute == item.route

                            NavigationBarItem(
                                selected = selected,

                                onClick = {
                                    if (currentRoute != item.route) {
                                        navController.navigate(item.route) {
                                            popUpTo(
                                                navController.graph
                                                    .findStartDestination().id
                                            ) {
                                                saveState = true
                                            }

                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },

                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },

                                label = {
                                    Column(
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = item.title,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.2.sp
                                        )

                                        if (selected) {
                                            Spacer(
                                                modifier = Modifier.height(3.dp)
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(BotanicalGreen)
                                            )
                                        }
                                    }
                                },

                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BotanicalGreen,
                                    selectedTextColor = BotanicalGreen,
                                    unselectedIconColor = InactiveTab,
                                    unselectedTextColor = InactiveTab,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = Screen.Login.route,
            modifier = Modifier.padding(innerPadding)
        ) {

            // LOGIN
            composable(Screen.Login.route) {
                LoginScreen(
                    sessionViewModel = sessionViewModel,

                    onLoginSuccess = {
                        val destination =
                            if (sessionState.onboardingCompleted) {
                                Screen.Home.route
                            } else {
                                Screen.Onboarding.route
                            }

                        navController.navigate(destination) {
                            popUpTo(Screen.Login.route) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    },

                    onNavigateToSignUp = {
                        navController.navigate(Screen.SignUp.route)
                    }
                )
            }

            // SIGN UP
            composable(Screen.SignUp.route) {
                SignUpScreen(
                    sessionViewModel = sessionViewModel,

                    onSignUpSuccess = {
                        // User must confirm email before logging in.
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.SignUp.route) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    },

                    onBackToLogin = {
                        navController.popBackStack()
                    }
                )
            }

            // ONBOARDING
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    sessionViewModel = sessionViewModel,

                    onOnboardingComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Onboarding.route) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }

            // HOME
            composable(Screen.Home.route) {
                HomeScreen(
                    sessionViewModel = sessionViewModel
                )
            }

            // CAMPUS MAP
            composable(Screen.CampusMap.route) {
                MapScreen(
                    onStartTracking = {
                        navController.navigate(Screen.Tracking.route)
                    }
                )
            }

            // TRACKING
            composable(Screen.Tracking.route) {
                Column {
                    TextButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Text("← Back to campus map")
                    }

                    TrackingScreen()
                }
            }

            // MISSIONS
            composable(Screen.Missions.route) {
                MissionListScreen(
                    viewModel = missionViewModel,

                    onMissionClick = { missionId ->
                        navController.navigate(
                            Screen.MissionDetail.createRoute(missionId)
                        )
                    }
                )
            }

            // MY GARDEN
            composable(Screen.MyGarden.route) {
                MyGardenScreen()
            }

            // LEADERBOARD
            composable(Screen.Leaderboard.route) {
                LeaderboardScreen()
            }

            // AI ASSISTANT
            composable(Screen.AIAssistant.route) {
                AIAssistantScreen()
            }

            // PROFILE
            composable(Screen.Profile.route) {
                ProfileScreen(
                    sessionViewModel = sessionViewModel,

                    onSignOut = {
                        sessionViewModel.logout()
                    }
                )
            }

            // MISSION DETAIL
            composable(
                route = Screen.MissionDetail.route,
                arguments = listOf(
                    navArgument("missionId") {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->

                val missionId =
                    backStackEntry.arguments?.getString("missionId") ?: ""

                MissionDetailScreen(
                    missionId = missionId,
                    viewModel = missionViewModel,

                    onBackClick = {
                        navController.popBackStack()
                    },

                    onMissionStarted = {
                        navController.navigate(
                            Screen.MissionTracking.createRoute(missionId)
                        )
                    }
                )
            }

            // MISSION TRACKING
            composable(Screen.MissionTracking.route) { entry ->

                val missionId =
                    entry.arguments?.getString("missionId")

                Column {
                    TextButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Text("← Back to mission")
                    }

                    TrackingScreen(
                        missionId = missionId
                    )
                }
            }
        }
    }
}
