package com.example.roaddamageapp.ui.course

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import com.example.roaddamageapp.ui.complaint.ComplaintViewModel
import com.example.roaddamageapp.ui.components.FullScreenLoading
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyDetailScreen(
    courseId: Long,
    onBack: () -> Unit,
    onHasChanges: (Boolean) -> Unit = {},
    onRegisterSaveAction: ((() -> Unit)?) -> Unit = {},
    viewModel: CourseViewModel = hiltViewModel(),
    complaintViewModel: ComplaintViewModel = hiltViewModel()
) {
    val courses    by viewModel.courses.collectAsStateWithLifecycle()
    val complaints by complaintViewModel.complaints.collectAsStateWithLifecycle()
    val chunks     by viewModel.getChunksForCourse(courseId).collectAsStateWithLifecycle(emptyList())
    val course     = courses.firstOrNull { it.id == courseId }

    if (course == null) {
        FullScreenLoading()
        return
    }

    var name        by remember(course.id) { mutableStateOf(course.name) }
    var description by remember(course.id) { mutableStateOf(course.description) }

    val isEditable = course.reviewStatus.isEmpty()

    val hasChanges = isEditable && (name != course.name || description != course.description)

    val isDuplicateTitle = remember(name, courses, complaints) {
        val trimmed = name.trim()
        trimmed.isNotBlank() && (
            courses.any    { it.name.trim().equals(trimmed, ignoreCase = true) && it.id != courseId } ||
            complaints.any { it.title.trim().equals(trimmed, ignoreCase = true) }
        )
    }

    var showDiscardDialog by remember { mutableStateOf(false) }

    LaunchedEffect(hasChanges) { onHasChanges(hasChanges) }

    SideEffect {
        if (isEditable) {
            onRegisterSaveAction { viewModel.updateCourse(course, name, description) }
        } else {
            onRegisterSaveAction(null)
        }
    }
    DisposableEffect(Unit) { onDispose { onRegisterSaveAction(null) } }

    BackHandler(hasChanges) { showDiscardDialog = true }

    fun handleBack() { if (hasChanges) showDiscardDialog = true else onBack() }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Unsaved changes") },
            text  = { Text("Discard your changes and go back?") },
            confirmButton   = { TextButton(onClick = { showDiscardDialog = false; onBack() }) { Text("Discard") } },
            dismissButton   = { TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") } }
        )
    }

    val date = remember(course.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(course.createdAt))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Survey Details") },
                navigationIcon = {
                    TextButton(onClick = { handleBack() }) { Text("Back") }
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.updateCourse(course, name, description)
                            onBack()
                        },
                        enabled = isEditable && hasChanges && !isDuplicateTitle
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Name
            OutlinedTextField(
                value          = name,
                onValueChange  = { if (isEditable) name = it },
                label          = { Text("Survey Name") },
                modifier       = Modifier.fillMaxWidth(),
                singleLine     = true,
                readOnly       = !isEditable,
                isError        = isDuplicateTitle,
                supportingText = if (isDuplicateTitle) {
                    { Text("Title already in use") }
                } else null
            )

            // Description
            OutlinedTextField(
                value         = description,
                onValueChange = { if (isEditable) description = it },
                label         = { Text("Description") },
                modifier      = Modifier.fillMaxWidth(),
                minLines      = 3,
                readOnly      = !isEditable
            )

            // Date + review status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Created: $date",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )
                if (course.reviewStatus.isNotEmpty()) {
                    ReviewStatusBadge(course.reviewStatus)
                }
            }

            HorizontalDivider()

            // Video recordings section
            Text(
                "Recordings (${chunks.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            if (chunks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No recordings yet", color = Color.Black)
                }
            } else {
                chunks.forEach { chunk ->
                    VideoChunkPlayer(chunk = chunk)
                }
            }
        }
    }
}

@Composable
private fun ReviewStatusBadge(reviewStatus: String) {
    val (containerColor, textColor) = when (reviewStatus) {
        "IN_REVIEW" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        "APPROVED"  -> Color(0xFFDCF5E7) to Color(0xFF1B7340)
        "REJECTED"  -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else        -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            reviewStatus.replace("_", " "),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun VideoChunkPlayer(chunk: VideoChunkEntity) {
    val context = LocalContext.current
    val localFile = remember(chunk.localFilePath) { File(chunk.localFilePath) }
    val hasLocalFile = localFile.exists()

    val chunkDate = remember(chunk.recordedAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(chunk.recordedAt))
    }

    Card(
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp),
        shape     = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(chunkDate, style = MaterialTheme.typography.labelSmall, color = Color.Black)
                Surface(
                    color = if (chunk.uploadStatus == "UPLOADED")
                        MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        chunk.uploadStatus,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (chunk.timeOfDay.isNotBlank()) {
                Text(
                    chunk.timeOfDay,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )
            }

            if (hasLocalFile) {
                Spacer(Modifier.height(8.dp))
                val player = remember(chunk.localFilePath) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.fromFile(localFile)))
                        prepare()
                    }
                }
                DisposableEffect(chunk.localFilePath) {
                    onDispose { player.release() }
                }
                var showFullscreen by remember { mutableStateOf(false) }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            setFullscreenButtonClickListener { showFullscreen = true }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                if (showFullscreen) {
                    Dialog(
                        onDismissRequest = { showFullscreen = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        ) {
                            val fullPlayer = remember {
                                ExoPlayer.Builder(context).build().apply {
                                    setMediaItem(MediaItem.fromUri(Uri.fromFile(localFile)))
                                    seekTo(player.currentPosition)
                                    prepare()
                                    playWhenReady = player.isPlaying
                                }
                            }
                            DisposableEffect(Unit) {
                                onDispose { fullPlayer.release() }
                            }
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        this.player = fullPlayer
                                        useController = true
                                        setFullscreenButtonClickListener { showFullscreen = false }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Video file not on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}
