package com.example.roaddamageapp.ui.recording

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import com.example.roaddamageapp.service.RecordingStateHolder
import com.example.roaddamageapp.ui.course.CourseViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val REQUIRED_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.ACCESS_FINE_LOCATION
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingScreen(
    courseId: Long,
    onBack: () -> Unit,
    onSubmitSuccess: () -> Unit = onBack,
    viewModel: RecordingViewModel = hiltViewModel(),
    courseViewModel: CourseViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val info by viewModel.recordingInfo.collectAsStateWithLifecycle()
    val chunks by courseViewModel.getChunksForCourse(courseId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var showPreview by remember { mutableStateOf(true) }
    var showChunkList by remember { mutableStateOf(false) }
    val isRecording = info.status == RecordingStateHolder.Status.RECORDING
    var showGpsDialog by remember { mutableStateOf(false) }

    // Hardware back: when viewing chunk list → return to recording view
    BackHandler(enabled = showChunkList) { showChunkList = false }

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

    // ── UI ────────────────────────────────────────────────────────────────────
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (showChunkList) "Recorded Clips" else "Survey Recording") },
                navigationIcon = {
                    if (showChunkList) {
                        IconButton(onClick = { showChunkList = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        TextButton(onClick = onBack) { Text("Cancel") }
                    }
                },
                actions = {
                    if (!showChunkList) {
                        IconButton(onClick = { showPreview = !showPreview }) {
                            Icon(
                                painter = painterResource(id = if (showPreview) R.drawable.video else R.drawable.no_video),
                                contentDescription = if (showPreview) "Hide preview" else "Show preview",
                                modifier = Modifier.size(24.dp),
                                tint = if (showPreview) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (showChunkList) {
            // ── Chunk list view ───────────────────────────────────────────────
            ChunkListView(
                chunks = chunks.sortedBy { it.recordedAt },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                onContinueRecording = { showChunkList = false }
            )
        } else {
            // ── Recording controls view ───────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!permissionsGranted) {
                    PermissionDeniedCard { permissionLauncher.launch(REQUIRED_PERMISSIONS) }
                    return@Column
                }

                // Top: error + status + stats
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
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
                    RecordingStatusIndicator(info.status)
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
                }

                // Middle: camera preview fills all remaining space
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (showPreview) {
                        if (isRecording) {
                            // Service owns the camera — just connect a surface
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).also { pv ->
                                        viewModel.setPreviewSurfaceProvider(pv.surfaceProvider)
                                    }
                                },
                                update = { pv ->
                                    viewModel.setPreviewSurfaceProvider(pv.surfaceProvider)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // IDLE: bind camera locally just for the viewfinder
                            val lifecycleOwner = LocalLifecycleOwner.current
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).also { pv ->
                                        val future = ProcessCameraProvider.getInstance(ctx)
                                        future.addListener({
                                            try {
                                                val camProvider = future.get()
                                                val preview = Preview.Builder().build()
                                                    .also { it.setSurfaceProvider(pv.surfaceProvider) }
                                                camProvider.unbindAll()
                                                camProvider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview
                                                )
                                            } catch (e: Exception) {
                                                android.util.Log.e("RecordingScreen", "Idle preview failed", e)
                                            }
                                        }, ContextCompat.getMainExecutor(ctx))
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Bottom: action buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            ) { Text("Start Recording", fontSize = 16.sp) }

                            OutlinedButton(
                                onClick = { showChunkList = true },
                                enabled = chunks.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) {
                                Text(
                                    if (chunks.isEmpty()) "No Recordings Yet"
                                    else "View Recordings (${chunks.size})",
                                    fontSize = 16.sp
                                )
                            }

                            Button(
                                onClick = {
                                    courseViewModel.completeCourse(courseId)
                                    onSubmitSuccess()
                                },
                                enabled = chunks.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) { Text("Submit Survey", fontSize = 16.sp) }
                        }
                        RecordingStateHolder.Status.RECORDING -> {
                            Button(
                                onClick = { viewModel.stopRecording() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) { Text("Stop Recording", fontSize = 16.sp) }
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
    }
}

@Composable
private fun ChunkListView(
    chunks: List<VideoChunkEntity>,
    modifier: Modifier = Modifier,
    onContinueRecording: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()) }

    Column(modifier = modifier) {
        if (chunks.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No clips recorded yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            Text(
                "${chunks.size} clip${if (chunks.size == 1) "" else "s"} recorded",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chunks, key = { it.id }) { chunk ->
                    ChunkItem(chunk = chunk, timeFmt = timeFmt)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onContinueRecording,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Continue Recording", fontSize = 16.sp)
        }
    }
}

@Composable
private fun ChunkItem(chunk: VideoChunkEntity, timeFmt: SimpleDateFormat) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    timeFmt.format(Date(chunk.recordedAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    formatDuration(chunk.durationSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    chunk.timeOfDay,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = when (chunk.uploadStatus) {
                    "UPLOADED" -> Color(0xFF43A047).copy(alpha = 0.15f)
                    "FAILED"   -> MaterialTheme.colorScheme.errorContainer
                    else       -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    when (chunk.uploadStatus) {
                        "UPLOADED" -> "Uploaded"
                        "FAILED"   -> "Failed"
                        "UPLOADING" -> "Uploading…"
                        else       -> "Pending"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (chunk.uploadStatus) {
                        "UPLOADED" -> Color(0xFF2E7D32)
                        "FAILED"   -> MaterialTheme.colorScheme.error
                        else       -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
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
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Black)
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
