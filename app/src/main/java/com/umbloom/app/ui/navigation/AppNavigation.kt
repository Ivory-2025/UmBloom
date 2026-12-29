package com.umbloom.app.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.umbloom.app.data.model.MissionCategory
import com.umbloom.app.domain.ongoingWalkingMission
import com.umbloom.app.ui.auth.LoginScreen
import com.umbloom.app.ui.auth.OnboardingScreen
import com.umbloom.app.ui.auth.SessionViewModel
import com.umbloom.app.ui.components.LoadingView
import com.umbloom.app.ui.mission.MissionDetailScreen
import com.umbloom.app.ui.mission.MissionListScreen
import com.umbloom.app.ui.mission.MissionViewModel
import com.umbloom.app.ui.leaderboard.LeaderboardScreen
import com.umbloom.app.ui.assistant.AssistantScreen
import com.umbloom.app.ui.theme.WarmCreamBg
import com.umbloom.app.ui.home.HomeScreen
import com.umbloom.app.ui.profile.XpHistoryScreen
import com.umbloom.app.ui.steps.PhoneStepsRewardDialog
import com.umbloom.app.ui.steps.PhoneStepsState
import com.umbloom.app.ui.steps.PhoneStepsViewModel

@Composable
fun AppNavigation(
    sessionViewModel: SessionViewModel = viewModel(),
    missionViewModel: MissionViewModel = viewModel(),
    phoneSteps: PhoneStepsViewModel = viewModel()
) {
    val navController = rememberNavController()
    val sessionState by sessionViewModel.uiState.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Missions need a signed-in user, so load them after sign-in, not when the app opens.
    LaunchedEffect(sessionState.userId) {
        if (sessionState.isLoggedIn) missionViewModel.onSignedIn()
    }

    // Steps counted while the app was closed: save them each time the app opens. Not during a
    // recorded walk, whose steps are saved with the walk; then it runs when that page closes.
    var stepsSaved by remember { mutableIntStateOf(0) }
    fun saveSteps() = phoneSteps.sync(sessionState.userId) {
        stepsSaved++
        missionViewModel.loadMissions()
    }
    val canSaveSteps = sessionState.isLoggedIn && !sessionState.needsOnboarding &&
        currentRoute != Screen.Tracking.route && currentRoute != Screen.MissionTracking.route
    LifecycleResumeEffect(sessionState.userId, canSaveSteps) {
        if (canSaveSteps) saveSteps()
        onPauseOrDispose { }
    }
    phoneSteps.reward?.let { if (canSaveSteps) PhoneStepsRewardDialog(it, phoneSteps::closeReward) }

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
                AppTopBar(
                    currentRoute = currentRoute,
                    onLeaderboard = { openSecondary(Screen.Leaderboard.route) },
                    onAiHelp = { navController.navigate(Screen.AIAssistant.route) { launchSingleTop = true } }
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                AppBottomBar(currentRoute) { route ->
                    // Home is the bottom of the stack, so go back to it. Navigating to it with
                    // restoreState would reopen the last page opened from Home, such as Missions.
                    val wentBackToHome = route == Screen.Home.route &&
                        navController.popBackStack(
                            Screen.Home.route,
                            inclusive = false,
                            saveState = true
                        )
                    // The history was opened from Profile, which is still under it.
                    val wentBackToProfile = route == Screen.Profile.route &&
                        currentRoute == Screen.XpHistory.route && navController.popBackStack()
                    if (!wentBackToHome && !wentBackToProfile) openSecondary(route)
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
            // Without consumeWindowInsets, a page with its own Scaffold (Missions) adds the status
            // bar height a second time and shows an empty band under the top bar.
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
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
                    sessionViewModel = sessionViewModel,
                    reloadKey = stepsSaved,
                    onOpenXpHistory = {
                        navController.navigate(Screen.XpHistory.route) { launchSingleTop = true }
                    }
                )
            }

            composable(Screen.XpHistory.route) {
                XpHistoryScreen(onBack = { navController.popBackStack() })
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
                    missionViewModel = missionViewModel,
                    reloadKey = stepsSaved,
                    stepsOff = phoneSteps.state == PhoneStepsState.NeedsPermission,
                    onOpenMissions = { navController.navigate(Screen.Missions.route) { launchSingleTop = true } },
                    onOpenMission = { missionId ->
                        navController.navigate(Screen.MissionDetail.createRoute(missionId))
                    }
                )
            }

            composable(Screen.CampusMap.route) {
                com.umbloom.app.ui.map.MapScreen(
                    onStartTracking = { placeCode, startNow ->
                        navController.navigate(Screen.Tracking.createRoute(placeCode, startNow))
                    },
                    onShuttleCheckIn = {
                        navController.navigate(Screen.ShuttleCheckIn.route)
                    }
                )
            }

            composable(Screen.ShuttleCheckIn.route) {
                com.umbloom.app.ui.checkin.ShuttleCheckInScreen(
                    onDone = { navController.popBackStack() },
                    onCheckedIn = { missionViewModel.loadMissions() }
                )
            }

            composable(
                Screen.Tracking.route,
                arguments = listOf(
                    androidx.navigation.navArgument("to") { nullable = true; defaultValue = null },
                    androidx.navigation.navArgument("start") {
                        type = androidx.navigation.NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                val missionState by missionViewModel.uiState.collectAsState()

                com.umbloom.app.ui.tracking.TrackingScreen(
                    missionId = ongoingWalkingMission(missionState.missions, missionState.userMissions)?.id,
                    destinationCode = entry.arguments?.getString("to"),
                    startNow = entry.arguments?.getBoolean("start") == true,
                    doneLabel = "Back to map",
                    onAccepted = { missionViewModel.loadMissions() },
                    onDone = { navController.popBackStack() }
                )
            }

            composable(Screen.Missions.route) {
                MissionListScreen(
                    viewModel = missionViewModel,
                    stepsState = phoneSteps.state,
                    onStepsPermission = { saveSteps() },
                    onMissionClick = { missionId ->
                        navController.navigate(Screen.MissionDetail.createRoute(missionId))
                    }
                )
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
                    onMissionStarted = { category ->
                        navController.navigate(
                            if (category == MissionCategory.SHUTTLE_BUS) Screen.ShuttleCheckIn.route
                            else Screen.MissionTracking.createRoute(missionId)
                        )
                    }
                )
            }

            composable(Screen.MissionTracking.route) { entry ->
                val missionId = entry.arguments?.getString("missionId")
                val missionState by missionViewModel.uiState.collectAsState()
                val category = missionState.missions.find { it.id == missionId }?.category

                com.umbloom.app.ui.tracking.TrackingScreen(
                    missionId = missionId,
                    cycling = category == MissionCategory.CYCLING,
                    onAccepted = { missionViewModel.loadMissions() },
                    onDone = { navController.popBackStack() }
                )
            }
        }
    }
}
