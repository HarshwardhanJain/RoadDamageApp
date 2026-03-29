package com.example.roaddamageapp.ui.recording

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.ui.res.painterResource
import com.example.roaddamageapp.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.service.RecordingStateHolder

private val REQUIRED_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.ACCESS_FINE_LOCATION
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingScreen(
    courseId: Long,
    onBack: () -> Unit,
    viewModel: RecordingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val info by viewModel.recordingInfo.collectAsStateWithLifecycle()

    var showPreview by remember { mutableStateOf(false) }
    val isRecording = info.status == RecordingStateHolder.Status.RECORDING
    var showGpsDialog by remember { mutableStateOf(false) }

    if (showGpsDialog) {
        AlertDialog(
            onDismissRequest = { showGpsDialog = false },
            title   = { Text("GPS Required") },
            text    = { Text("Please enable GPS before starting a survey.") },
            confirmButton = {
                TextButton(onClick = {
                    showGpsDialog = false
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) { Text("Open Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showGpsDialog = false }) { Text("Cancel") }
            }
        )
    }

    // ── Permission state ──────────────────────────────────────────────────────
    var permissionsGranted by remember {
        mutableStateOf(REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results -> permissionsGranted = results.values.all { it } }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) permissionLauncher.launch(REQUIRED_PERMISSIONS)
    }

    // Clear preview surface when toggled off or screen leaves composition
    DisposableEffect(Unit) {
        onDispose { viewModel.setPreviewSurfaceProvider(null) }
    }
    LaunchedEffect(showPreview) {
        if (!showPreview) viewModel.setPreviewSurfaceProvider(null)
    }
    // Auto-hide preview when recording stops
    LaunchedEffect(isRecording) {
        if (!isRecording) showPreview = false
    }

    // ── UI ────────────────────────────────────────────────────────────────────
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Survey Recording") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Preview toggle — only active while recording
                    IconButton(
                        onClick = { if (isRecording) showPreview = !showPreview },
                        enabled = isRecording
                    ) {
                        Icon(
                            painter = painterResource(id = if (showPreview) R.drawable.video else R.drawable.no_video),
                            contentDescription = if (showPreview) "Hide preview" else "Show preview",
                            modifier = Modifier.size(24.dp),
                            tint = if (isRecording) {
                                if (showPreview) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!permissionsGranted) {
                PermissionDeniedCard { permissionLauncher.launch(REQUIRED_PERMISSIONS) }
                return@Column
            }

            // Error banner
            val errorMsg = info.error
            if (errorMsg != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        text = errorMsg,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // Status indicator
            RecordingStatusIndicator(info.status)

            // Camera preview (shown when toggled on during recording)
            if (showPreview && isRecording) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { pv ->
                            viewModel.setPreviewSurfaceProvider(pv.surfaceProvider)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Spacer(Modifier.weight(1f))
            }

            // Stats (shown while recording or stopping)
            if (isRecording || info.status == RecordingStateHolder.Status.STOPPING) {
                StatsRow(
                    label1 = "Total Time", value1 = viewModel.formatTime(info.totalElapsedSeconds),
                    label2 = "Chunk",      value2 = "#${info.chunkNumber} — ${viewModel.formatTime(info.chunkElapsedSeconds)}"
                )
                StatsRow(
                    label1 = "Distance",    value1 = viewModel.formatDistance(info.distanceMetres),
                    label2 = "Time of Day", value2 = info.timeOfDay
                )
                GpsStatusRow(info.gpsAcquired)
            }

            // Start / Stop button
            when (info.status) {
                RecordingStateHolder.Status.IDLE -> {
                    Button(
                        onClick = {
                            val lm = context.getSystemService(LocationManager::class.java)
                            if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) {
                                showGpsDialog = true
                            } else {
                                viewModel.startRecording(courseId)
                            }
                        },
                        enabled = permissionsGranted,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) { Text("Start Survey", fontSize = 16.sp) }
                }
                RecordingStateHolder.Status.RECORDING -> {
                    Button(
                        onClick = { viewModel.stopRecording() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) { Text("Stop Survey", fontSize = 16.sp) }
                }
                RecordingStateHolder.Status.STOPPING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Stopping…", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingStatusIndicator(status: RecordingStateHolder.Status) {
    val (color, label) = when (status) {
        RecordingStateHolder.Status.IDLE      -> MaterialTheme.colorScheme.outline to "Idle"
        RecordingStateHolder.Status.RECORDING -> Color(0xFFE53935) to "● Recording"
        RecordingStateHolder.Status.STOPPING  -> MaterialTheme.colorScheme.tertiary to "Stopping…"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.headlineSmall,
        color = color,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun StatsRow(label1: String, value1: String, label2: String, value2: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatCard(label1, value1, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        StatCard(label2, value2, Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = Color.Black)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GpsStatusRow(acquired: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.LocationOn,
            contentDescription = null,
            tint = if (acquired) Color(0xFF43A047) else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            if (acquired) "GPS active" else "Acquiring GPS…",
            style = MaterialTheme.typography.bodySmall,
            color = if (acquired) Color(0xFF43A047) else MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun PermissionDeniedCard(onRetry: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Permissions Required", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Camera, microphone, and location permissions are needed to record surveys.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Grant Permissions") }
        }
    }
}
