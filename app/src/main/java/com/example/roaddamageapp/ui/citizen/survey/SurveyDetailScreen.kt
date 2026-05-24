package com.example.roaddamageapp.ui.citizen.survey

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.theme.BrandBlue
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyDetailScreen(
    courseId: Long,
    onBack: () -> Unit,
    viewModel: SurveyViewModel = hiltViewModel()
) {
    val courses           by viewModel.courses.collectAsStateWithLifecycle()
    val chunks            by viewModel.getChunksForCourse(courseId).collectAsStateWithLifecycle(emptyList())
    val serverVideoUrls   by viewModel.serverVideoUrls.collectAsStateWithLifecycle()
    val uploadStatuses    by viewModel.courseUploadStatuses.collectAsStateWithLifecycle()
    val course            = courses.firstOrNull { it.id == courseId }

    if (course == null) {
        FullScreenLoading()
        return
    }

    // Fetch server video URLs when no local chunks exist
    LaunchedEffect(courseId, chunks.size, course.serverSurveyId) {
        if (chunks.isEmpty() && course.serverSurveyId != null) {
            viewModel.fetchServerVideoUrls(courseId, course.serverSurveyId)
        }
    }

    val serverUrls = serverVideoUrls[courseId] ?: emptyList()

    val date = remember(course.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(course.createdAt))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Survey Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            color = Color.Black
                        )
                    }
                    if (course.reviewStatus.isNotEmpty()) {
                        ReviewStatusBadge(course.reviewStatus)
                    }
                }
            }

            // Name & Description — read-only info fields
            InfoField(label = "Survey Name", value = course.name)
            InfoField(label = "Description", value = course.description, minLines = 3)

            HorizontalDivider()

            // Video recordings section
            val totalRecordings = if (chunks.isNotEmpty()) chunks.size else serverUrls.size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Recordings ($totalRecordings)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black
                )
                uploadStatuses[courseId]?.let { UploadStatusBadge(it) }
            }

            when {
                chunks.isNotEmpty() -> chunks.forEach { chunk -> VideoChunkPlayer(chunk = chunk) }
                serverUrls.isNotEmpty() -> serverUrls.forEach { url -> ServerVideoPlayer(url = url) }
                else -> Surface(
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
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoField(label: String, value: String, minLines: Int = 1) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.Black
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                value,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Black,
                minLines = minLines
            )
        }
    }
}

@Composable
private fun ReviewStatusBadge(reviewStatus: String) {
    val (containerColor, textColor) = when (reviewStatus) {
        "REJECTED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else       -> MaterialTheme.colorScheme.primaryContainer to BrandBlue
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
private fun ServerVideoPlayer(url: String) {
    val context = LocalContext.current
    Card(
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp),
        shape     = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                UploadStatusBadge("UPLOADED")
            }
            Spacer(Modifier.height(6.dp))
            val player = remember(url) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(android.net.Uri.parse(url)))
                    prepare()
                }
            }
            DisposableEffect(url) { onDispose { player.release() } }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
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
                    color = Color.Black
                )
                UploadStatusBadge(chunk.uploadStatus)
            }

            if (chunk.timeOfDay.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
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
                        color = Color.Black.copy(alpha = 0.4f)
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
            fontWeight = FontWeight.SemiBold
        )
    }
}
