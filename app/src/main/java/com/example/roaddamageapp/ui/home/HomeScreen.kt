package com.example.roaddamageapp.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.components.FullScreenLoading

@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onStartRecording: (courseId: Long) -> Unit = {},
    onReportDamage: () -> Unit = {},
    onViewMap: () -> Unit = {},
    onSettings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.logoutEvent.collect { onLogout() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            uiState.loading -> FullScreenLoading()

            uiState.error != null -> {
                Text("Error: ${uiState.error}", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { viewModel.loadUser() }) { Text("Retry") }
            }

            uiState.user != null -> {
                val user = uiState.user!!
                Text("Welcome, ${user.name}", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Email: ${user.email}")
                Spacer(Modifier.height(4.dp))

                // Role badge
                val roleLabel = when (user.role) {
                    "admin" -> "Administrator"
                    else -> "Citizen"
                }
                AssistChip(
                    onClick = {},
                    label = { Text(roleLabel) }
                )

                Spacer(Modifier.height(32.dp))

                Button(
                    onClick  = { onStartRecording(0L) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Start Survey") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick  = { onReportDamage() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Report Road Damage") }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick  = onViewMap,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("View Damage Map") }

                Spacer(Modifier.height(16.dp))

                OutlinedButton(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Settings") }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(onClick = { viewModel.logout() }) {
                    Text("Logout")
                }
            }
        }
    }
}
