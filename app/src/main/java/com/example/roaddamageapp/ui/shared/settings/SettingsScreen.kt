package com.example.roaddamageapp.ui.shared.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.util.UserSession

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userSession: UserSession,
    onLogout: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Slider position in minutes (1–30)
    val durationMinutes = (state.chunkDurationSeconds / 60).coerceIn(1, 30)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = { Text("Profile") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {

            // ── Account info ────────────────────────────────────────────
            Text("Account", style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LabelValue("Name", userSession.userName.ifBlank { "—" })
                    LabelValue("Email", userSession.userEmail.ifBlank { "—" })
                    LabelValue("Role", userSession.userRole.replaceFirstChar { it.uppercase() })
                }
            }

            HorizontalDivider()

            // ── Recording settings ──────────────────────────────────────
            if (userSession.userRole != "admin") {
                Text("Recording", style = MaterialTheme.typography.titleMedium)

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chunk duration", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "$durationMinutes min",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Slider(
                        value = durationMinutes.toFloat(),
                        onValueChange = { viewModel.setChunkDuration((it.toInt() * 60)) },
                        valueRange = 1f..30f,
                        steps = 28,  // 1..30 = 30 positions, steps = positions - 2
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Each video segment will be split every $durationMinutes minute(s) for upload.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()
            }

            if (onLogout != null) {
                HorizontalDivider()

                OutlinedButton(
                    onClick  = onLogout,
                    modifier = Modifier.fillMaxWidth(),
                    colors   = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Logout") }
            }
        }
    }
}

@Composable
private fun LabelValue(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
