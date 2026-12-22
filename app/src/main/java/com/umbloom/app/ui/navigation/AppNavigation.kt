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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import com.umbloom.app.ui.components.LoadingView
import com.umbloom.app.ui.mission.MissionDetailScreen
import com.umbloom.app.ui.mission.MissionListScreen
import com.umbloom.app.ui.mission.MissionViewModel
import com.umbloom.app.ui.leaderboard.LeaderboardScreen
import com.umbloom.app.ui.garden.GardenScreen
import com.umbloom.app.ui.assistant.AssistantScreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.InactiveTab
import com.umbloom.app.ui.theme.WarmCreamBg
import com.umbloom.app.ui.home.HomeScreen

@Composable
fun AppNavigation(
    sessionViewModel: SessionViewModel = viewModel(),
    missionViewModel: MissionViewModel = viewModel()
) {
    val navController = rememberNavController()
    val sessionState by sessionViewModel.uiState.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Missions need a signed-in user, so load them after sign-in, not when the app opens.
    LaunchedEffect(sessionState.userId) {
        if (sessionState.isLoggedIn) missionViewModel.onSignedIn()
    }

    val mainRoutes = bottomNavItems.map { it.route }
    val showTopBar = sessionState.isLoggedIn &&
        (currentRoute in mainRoutes || currentRoute in secondaryRoutes)
    val showBottomBar = showTopBar || (sessionState.isLoggedIn && currentRoute == Screen.AIAssistant.route)

    fun openSecondary(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        containerColor = WarmCreamBg,
        topBar = {
            if (showTopBar) {
                Column {
                    Surface(color = Color.White.copy(alpha = 0.95f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .height(48.dp)
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "UMbloom",
                                modifier = Modifier.weight(1f),
                                color = BotanicalGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            IconButton(onClick = { openSecondary(Screen.Leaderboard.route) }) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = "Leaderboard",
                                    tint = if (currentRoute == Screen.Leaderboard.route) BotanicalGreen else InactiveTab
                                )
                            }
                            IconButton(onClick = {
                                navController.navigate(Screen.AIAssistant.route) { launchSingleTop = true }
                            }) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "AI Help",
                                    tint = InactiveTab
                                )
                            }
                            IconButton(onClick = { openSecondary(Screen.Profile.route) }) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = "Profile",
                                    tint = if (currentRoute == Screen.Profile.route) BotanicalGreen else InactiveTab
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = HairlineBorder)
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = HairlineBorder)
                    NavigationBar(
                        containerColor = Color.White.copy(alpha = 0.95f),
                        tonalElevation = 0.dp
                    ) {
                        bottomNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    // Home is the bottom of the stack, so go back to it. Navigating to it with
                                    // restoreState would reopen the last page opened from Home, such as Missions.
                                    val wentBackToHome = item.route == Screen.Home.route &&
                                        navController.popBackStack(
                                            Screen.Home.route,
                                            inclusive = false,
                                            saveState = true
                                        )
                                    if (!wentBackToHome) openSecondary(item.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = item.title,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.2.sp
                                        )
                                        if (selected) {
                                            Spacer(modifier = Modifier.height(3.dp))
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
        // Wait until Supabase has restored (or not found) a saved session, so a signed-in user
        // is not flashed the login screen on every app start.
        if (sessionState.isRestoringSession) {
            LoadingView(
                modifier = Modifier.padding(innerPadding),
                message = "Restoring your session..."
            )
            return@Scaffold
        }

        val startDestination = when {
            !sessionState.isLoggedIn -> Screen.Login.route
            sessionState.needsOnboarding -> Screen.Onboarding.route
            else -> Screen.Home.route
        }

        // React to sign-in / sign-out that happens after the first screen is shown.
        LaunchedEffect(sessionState.isLoggedIn) {
            val route = navController.currentDestination?.route
            val onAuthScreen = route == Screen.Login.route || route == Screen.SignUp.route
            if (!sessionState.isLoggedIn && !onAuthScreen) {
                navController.navigate(Screen.Login.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            } else if (sessionState.isLoggedIn && onAuthScreen) {
                val target = if (sessionState.needsOnboarding) Screen.Onboarding.route else Screen.Home.route
                navController.navigate(target) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Login.route) {
                LoginScreen(
                    sessionViewModel = sessionViewModel,
                    onNavigateToSignUp = {
                        navController.navigate(Screen.SignUp.route)
                    }
                )
            }

            composable(Screen.Profile.route) {
                com.umbloom.app.ui.profile.ProfileScreen(
                    sessionViewModel = sessionViewModel
                )
            }

            composable(Screen.SignUp.route) {
                com.umbloom.app.ui.auth.SignUpScreen(
                    sessionViewModel = sessionViewModel,
                    // Only called when email confirmation is on: go back to Login, which shows
                    // "check your inbox". If a session was created, the LaunchedEffect above moves on.
                    onSignUpSuccess = {
                        navController.popBackStack(Screen.Login.route, inclusive = false)
                    },
                    onBackToLogin = {
                        navController.popBackStack()
                    }
                )
            }

            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    sessionViewModel = sessionViewModel,
                    onOnboardingComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Onboarding.route) {
                                inclusive = true
                            }
                        }
                    }
                )
            }

            composable(Screen.Home.route) {
                HomeScreen(
                    sessionViewModel = sessionViewModel,
                    onOpenMissions = { navController.navigate(Screen.Missions.route) { launchSingleTop = true } }
                )
            }

            composable(Screen.CampusMap.route) {
                com.umbloom.app.ui.map.MapScreen(
                    onStartTracking = {
                        navController.navigate(Screen.Tracking.route)
                    },
                    onScanShuttle = {
                        navController.navigate(Screen.ShuttleCheckIn.route)
                    }
                )
            }

            composable(Screen.ShuttleCheckIn.route) {
                com.umbloom.app.ui.checkin.QrScanScreen(onDone = { navController.popBackStack() })
            }

            composable(Screen.Tracking.route) {
                Column {
                    androidx.compose.material3.TextButton(
                        onClick = { navController.popBackStack() }
                    ) {
                        Text("← Back to campus map")
                    }

                    com.umbloom.app.ui.tracking.TrackingScreen(
                        onDone = { navController.popBackStack() }
                    )
                }
            }

            composable(Screen.Missions.route) {
                MissionListScreen(
                    viewModel = missionViewModel,
                    onMissionClick = { missionId ->
                        navController.navigate(Screen.MissionDetail.createRoute(missionId))
                    }
                )
            }

            composable(Screen.MyGarden.route) {
                GardenScreen()
            }

            composable(Screen.Leaderboard.route) {
                LeaderboardScreen()
            }

            composable(Screen.AIAssistant.route) {
                AssistantScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = Screen.MissionDetail.route,
                arguments = listOf(navArgument("missionId") { type = NavType.StringType })
            ) { backStackEntry ->
                val missionId = backStackEntry.arguments?.getString("missionId") ?: ""
                MissionDetailScreen(
                    missionId = missionId,
                    viewModel = missionViewModel,
                    onBackClick = { navController.popBackStack() },
                    onMissionStarted = {
                        navController.navigate(
                            Screen.MissionTracking.createRoute(missionId)
                        )
                    }
                )
            }

            composable(Screen.MissionTracking.route) { entry ->
                val missionId = entry.arguments?.getString("missionId")

                Column {
                    androidx.compose.material3.TextButton(
                        onClick = { navController.popBackStack() }
                    ) {
                        Text("← Back to mission")
                    }

                    com.umbloom.app.ui.tracking.TrackingScreen(
                        missionId = missionId,
                        onDone = {
                            missionViewModel.loadMissions()
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }
}
