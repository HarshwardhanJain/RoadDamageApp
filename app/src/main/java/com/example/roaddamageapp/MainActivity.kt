package com.example.roaddamageapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import com.example.roaddamageapp.navigation.AppNavHost
import com.example.roaddamageapp.navigation.Routes
import com.example.roaddamageapp.ui.common.BanScreen
import com.example.roaddamageapp.ui.theme.RoadDamageAppTheme
import com.example.roaddamageapp.util.BanEventBus
import com.example.roaddamageapp.util.BanInfo
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var banEventBus: BanEventBus
    @Inject lateinit var userSession: UserSession
    @Inject lateinit var userPrefsRepo: UserPreferencesRepository
    @Inject lateinit var apiService: ApiService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light status bar icons so they show on the cream background
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = true
        setContent {
            RoadDamageAppTheme {
                val navController = rememberNavController()
                var banInfo by remember { mutableStateOf<BanInfo?>(null) }

                // Collect ban events emitted by BanCheckInterceptor
                LaunchedEffect(Unit) {
                    banEventBus.banEvents.collect { info ->
                        banInfo = info
                    }
                }

                Surface(color = MaterialTheme.colorScheme.background) {
                    val currentBan = banInfo
                    if (currentBan != null) {
                        BanScreen(
                            banInfo = currentBan,
                            onLogout = {
                                banInfo = null
                                navController.navigate(Routes.Login.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        )
                    } else {
                        AppNavHost(
                            navController = navController,
                            userSession = userSession,
                            userPrefsRepo = userPrefsRepo,
                            apiService = apiService
                        )
                    }
                }
            }
        }
    }
}
