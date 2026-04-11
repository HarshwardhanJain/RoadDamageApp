package com.example.roaddamageapp.ui.course

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.roaddamageapp.R
import com.example.roaddamageapp.ui.theme.BrandBlue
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
                    IconButton(onClick = { handleBack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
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
            // Metadata card — date + review status
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painterResource(R.drawable.calendar),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            date,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (course.reviewStatus.isNotEmpty()) {
                        ReviewStatusBadge(course.reviewStatus)
                    }
                }
            }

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

            HorizontalDivider()

            // Video recordings section
            Text(
                "Recordings (${chunks.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            if (chunks.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "No recordings yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
        "REJECTED"  -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else        -> MaterialTheme.colorScheme.primaryContainer to BrandBlue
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
                Text(
                    chunkDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                UploadStatusBadge(chunk.uploadStatus)
            }

            if (chunk.timeOfDay.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    chunk.timeOfDay,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun UploadStatusBadge(status: String) {
    val (containerColor, textColor) = when (status) {
        "FAILED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else     -> MaterialTheme.colorScheme.primaryContainer to BrandBlue
    }
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            status,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Medium
        )
    }
}
