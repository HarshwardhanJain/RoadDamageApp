package com.example.roaddamageapp.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import com.example.roaddamageapp.ui.auth.LoginScreen
import com.example.roaddamageapp.ui.auth.SignupScreen
import com.example.roaddamageapp.ui.course.CourseListScreen
import com.example.roaddamageapp.ui.course.CreateCourseScreen
import com.example.roaddamageapp.ui.main.MainShell
import com.example.roaddamageapp.ui.recording.RecordingScreen
import com.example.roaddamageapp.ui.splash.SplashScreen
import com.example.roaddamageapp.util.UserSession

sealed class Routes(val route: String) {
    data object Login         : Routes("login")
    data object Signup        : Routes("signup")
    data object Home          : Routes("home")
    data object CourseList    : Routes("courses")
    data object CreateCourse  : Routes("courses/new")
    data object MyComplaints  : Routes("complaints")
    data object ReportDamage  : Routes("complaints/new")
    data object DamageMap     : Routes("map")
    data object Settings         : Routes("settings")
    data object Recording     : Routes("recording/{courseId}") {
        fun withCourse(courseId: Long) = "recording/$courseId"
    }
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    userSession: UserSession,
    userPrefsRepo: UserPreferencesRepository,
    apiService: ApiService
) {
    // Determine the correct start destination before rendering the nav graph.
    // If a token was persisted (Remember Me), also restore UserSession so home-screen
    // ViewModels read the correct userId when they are first initialized.
    var startDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        // Ensure TokenProvider is synced from DataStore before the network call fires.
        userPrefsRepo.tokenFlow.first()
        startDestination = try {
            // Always probe the server. Success means token is valid → go Home.
            // HttpException (401/403) means server is up but not authenticated → Login.
            // IOException / SocketTimeoutException means server unreachable → Login.
            val me = apiService.me()
            userSession.userId        = me.id
            userSession.userEmail     = me.email
            userSession.userName      = me.name
            userSession.userRole      = me.role
            userSession.userPhone     = me.mobile ?: ""
            val parts = me.name.trim().split(" ", limit = 2)
            userSession.userFirstName = parts.getOrElse(0) { "" }
            userSession.userLastName  = parts.getOrElse(1) { "" }
            Routes.Home.route
        } catch (e: Exception) {
            Routes.Login.route
        }
    }
    val dest = startDestination
    if (dest == null) {
        SplashScreen()
        return
    }

    NavHost(navController = navController, startDestination = dest) {

        composable(Routes.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                    }
                },
                onGoToSignup = { navController.navigate(Routes.Signup.route) }
            )
        }

        composable(Routes.Signup.route) {
            SignupScreen(
                onSignupSuccess = { navController.popBackStack() },
                onGoBack = { navController.popBackStack() }
            )
        }

        // Main shell: handles Home, Map, Reports, Settings tabs with wavy bottom nav
        composable(Routes.Home.route) {
            MainShell(
                onLogout = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onStartRecording = {
                    // Skip the course list (visible in Submissions) and go directly to create a new survey
                    navController.navigate(Routes.CreateCourse.route)
                },
                userSession = userSession
            )
        }

        composable(Routes.CourseList.route) {
            CourseListScreen(
                onStartRecording = { courseId ->
                    navController.navigate(Routes.Recording.withCourse(courseId))
                },
                onCreateCourse = { navController.navigate(Routes.CreateCourse.route) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CreateCourse.route) {
            CreateCourseScreen(
                onCourseCreated = { courseId ->
                    navController.popBackStack()
                    navController.navigate(Routes.Recording.withCourse(courseId))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.Recording.route,
            arguments = listOf(navArgument("courseId") { type = NavType.LongType })
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getLong("courseId") ?: -1L
            RecordingScreen(
                courseId = courseId,
                onBack   = { navController.popBackStack() }
            )
        }
    }
}
