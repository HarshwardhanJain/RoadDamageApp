package com.example.roaddamageapp.ui.citizen.recording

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import com.example.roaddamageapp.service.RecordingStateHolder
import com.example.roaddamageapp.ui.citizen.survey.SurveyViewModel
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
    courseViewModel: SurveyViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val info by viewModel.recordingInfo.collectAsStateWithLifecycle()
    val chunks by courseViewModel.getChunksForCourse(courseId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var showPreview by remember { mutableStateOf(true) }
    var showChunkList by remember { mutableStateOf(false) }
    val isRecording = info.status == RecordingStateHolder.Status.RECORDING
    var showGpsDialog by remember { mutableStateOf(false) }

    fun handleBack() {
        coroutineScope.launch {
            courseViewModel.deleteIfEmpty(courseId)
            onBack()
        }
    }

    BackHandler(enabled = showChunkList) { showChunkList = false }
    BackHandler(enabled = !showChunkList && chunks.isEmpty()) { handleBack() }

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

    DisposableEffect(Unit) {
        onDispose { viewModel.setPreviewSurfaceProvider(null) }
    }
    LaunchedEffect(showPreview) {
        if (!showPreview) viewModel.setPreviewSurfaceProvider(null)
    }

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
                        TextButton(onClick = { handleBack() }) { Text("Cancel") }
                    }
                },
                actions = {
                    if (!showChunkList) {
                        IconButton(onClick = { showPreview = !showPreview }) {
                            Icon(
                                painter = painterResource(
                                    id = if (showPreview) R.drawable.video else R.drawable.no_video
                                ),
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
            ChunkListView(
                chunks = chunks.sortedBy { it.recordedAt },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                onContinueRecording = { showChunkList = false }
            )
            return@Scaffold
        }

        if (!permissionsGranted) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                PermissionDeniedCard { permissionLauncher.launch(REQUIRED_PERMISSIONS) }
            }
            return@Scaffold
        }

        // Full-screen camera preview with overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── Camera preview — always fills the entire box ──────────────────
            if (showPreview) {
                when (info.status) {
                    RecordingStateHolder.Status.RECORDING -> {
                        // Service owns the camera — connect a surface to its Preview use case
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
                    }
                    RecordingStateHolder.Status.STOPPING -> {
                        // Service is still mid-finalization — don't touch the camera.
                        // Show a dark scrim so there's no frozen-frame artifact.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1A1A1A)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                    RecordingStateHolder.Status.IDLE -> {
                        // Service is gone — safe to bind camera locally for the viewfinder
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
            } else {
                // No preview — dark background so overlays remain readable
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1A1A1A))
                )
            }

            // ── Top overlay: status + stats (only while recording/stopping) ───
            if (isRecording || info.status == RecordingStateHolder.Status.STOPPING) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    info.error?.let { err ->
                        Text(
                            err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    RecordingStatusIndicator(info.status)
                    StatsRow(
                        label1 = "Total", value1 = viewModel.formatTime(info.totalElapsedSeconds),
                        label2 = "Chunk", value2 = "#${info.chunkNumber} — ${viewModel.formatTime(info.chunkElapsedSeconds)}"
                    )
                    StatsRow(
                        label1 = "Distance",    value1 = viewModel.formatDistance(info.distanceMetres),
                        label2 = "Time of Day", value2 = info.timeOfDay
                    )
                    GpsStatusRow(info.gpsAcquired)
                }
            } else {
                // IDLE: show status label + error if any
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    info.error?.let { err ->
                        Text(
                            err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    RecordingStatusIndicator(info.status)
                }
            }

            // ── Bottom overlay: action buttons ────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.60f))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 20.dp),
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
                            enabled  = permissionsGranted,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) { Text("Start Recording", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick  = { showChunkList = true },
                                enabled  = chunks.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors   = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.4f)
                                )
                            ) {
                                Text(
                                    if (chunks.isEmpty()) "No Clips" else "Clips (${chunks.size})",
                                    fontSize = 14.sp
                                )
                            }
                            Button(
                                onClick  = {
                                    courseViewModel.completeCourse(courseId)
                                    onSubmitSuccess()
                                },
                                enabled  = chunks.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Submit", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }

                    RecordingStateHolder.Status.RECORDING -> {
                        Button(
                            onClick  = { viewModel.stopRecording() },
                            colors   = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) { Text("Stop Recording", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                    }

                    RecordingStateHolder.Status.STOPPING -> {
                        Button(
                            onClick  = {},
                            enabled  = false,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier    = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color       = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Saving clip…", fontSize = 16.sp)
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
                style    = MaterialTheme.typography.labelLarge,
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
            onClick  = onContinueRecording,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Continue Recording", fontSize = 16.sp) }
    }
}

@Composable
private fun ChunkItem(chunk: VideoChunkEntity, timeFmt: SimpleDateFormat) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier  = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    timeFmt.format(Date(chunk.recordedAt)),
                    style      = MaterialTheme.typography.bodyMedium,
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
                    style    = MaterialTheme.typography.labelSmall
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = when (chunk.uploadStatus) {
                    "UPLOADED"  -> Color(0xFF43A047).copy(alpha = 0.15f)
                    "FAILED"    -> MaterialTheme.colorScheme.errorContainer
                    else        -> MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    when (chunk.uploadStatus) {
                        "UPLOADED"  -> "Uploaded"
                        "FAILED"    -> "Failed"
                        "UPLOADING" -> "Uploading…"
                        else        -> "Pending"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style    = MaterialTheme.typography.labelSmall,
                    color    = when (chunk.uploadStatus) {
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
        RecordingStateHolder.Status.IDLE      -> Color.White.copy(alpha = 0.8f) to "Ready"
        RecordingStateHolder.Status.RECORDING -> Color(0xFFEF5350) to "● REC"
        RecordingStateHolder.Status.STOPPING  -> Color.White.copy(alpha = 0.7f) to "Saving…"
    }
    Text(
        text       = label,
        style      = MaterialTheme.typography.titleMedium,
        color      = color,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun StatsRow(label1: String, value1: String, label2: String, value2: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatPill(label1, value1, Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        StatPill(label2, value2, Modifier.weight(1f))
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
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
            tint     = if (acquired) Color(0xFF66BB6A) else Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            if (acquired) "GPS active" else "Acquiring GPS…",
            style = MaterialTheme.typography.bodySmall,
            color = if (acquired) Color(0xFF66BB6A) else Color.White.copy(alpha = 0.5f)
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
