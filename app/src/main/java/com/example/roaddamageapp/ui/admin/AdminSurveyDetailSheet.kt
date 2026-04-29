package com.example.roaddamageapp.ui.admin

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import com.example.roaddamageapp.ui.theme.BrandBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSurveyDetailSheet(
    item: AdminSubmissionItem,
    onDismiss: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reRunState       by viewModel.reRunState.collectAsStateWithLifecycle()
    val warnState        by viewModel.warnState.collectAsStateWithLifecycle()
    val warnPreviewState by viewModel.warnPreviewState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    var showVideosSheet         by remember { mutableStateOf(false) }
    var showAnalyzedVideosSheet by remember { mutableStateOf(false) }
    var showWarnDialog          by remember { mutableStateOf(false) }

    val userSubmissions = remember(submissionsState.items, item.submittedBy) {
        submissionsState.items.filter { it.submittedBy == item.submittedBy }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearReRunState()
            viewModel.clearWarnState()
            viewModel.clearWarnPreview()
        }
    }

    if (showWarnDialog) {
        IssueWarnDialog(
            userSubmissions  = userSubmissions,
            preSelectedId    = item.id,
            preSelectedType  = item.type.name,
            previewLoading   = warnPreviewState.loading,
            previewMessage   = warnPreviewState.message,
            previewError     = warnPreviewState.error,
            onGenerate       = { type, id -> viewModel.generateWarnMessage(type, id) },
            onDismiss        = { showWarnDialog = false; viewModel.clearWarnPreview() },
            onConfirm        = { type, id, msg ->
                viewModel.issueWarn(type, id, msg)
                showWarnDialog = false
                viewModel.clearWarnPreview()
            }
        )
    }

    if (showVideosSheet) {
        SurveyVideosSheet(
            surveyId = item.id,
            onDismiss = { showVideosSheet = false },
            viewModel = viewModel
        )
    }

    if (showAnalyzedVideosSheet) {
        SurveyAnalyzedVideosSheet(
            surveyId = item.id,
            onDismiss = { showAnalyzedVideosSheet = false },
            viewModel = viewModel
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: title + status badge
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top
            ) {
                Text(
                    item.title,
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier   = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SurveyStatusBadge(item.status)
            }

            Text(
                item.submittedBy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            val date = remember(item.submittedAt) {
                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                    .format(Date(item.submittedAt))
            }
            SurveyDetailRow("Submitted", date)

            if (!item.description.isNullOrBlank()) {
                HorizontalDivider()
                Text(
                    "Description",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
            }

            if (item.hasVideo) {
                HorizontalDivider()
                Button(
                    onClick  = { showVideosSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape    = RoundedCornerShape(8.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor   = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(painter = painterResource(id = R.drawable.video), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("View Videos", fontWeight = FontWeight.Medium)
                }
            }

            // AI Analysis section
            HorizontalDivider()
            Text(
                "AI Analysis",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val detection = item.detection
            if (detection != null) {
                // View AI Analyzed Videos — sits between the section header and the results
                Button(
                    onClick  = { showAnalyzedVideosSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape    = RoundedCornerShape(8.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor   = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(painter = painterResource(id = R.drawable.video), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("View AI Analyzed Videos", fontWeight = FontWeight.Medium)
                }
                if (detection.detected) {
                    SurveyDetailRow("Damage Found", "Yes")
                    detection.avgConfidence?.let {
                        SurveyDetailRow("Avg Confidence", "%.0f%%".format(it * 100))
                    }
                    SurveyDetailRow("Total Detections", "${detection.detectionCount}")
                    detection.framesProcessed?.let { SurveyDetailRow("Frames Analysed", "$it") }

                    val breakdown = detection.damageBreakdown
                    if (!breakdown.isNullOrEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Damage Types",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        breakdown.forEach { dmg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    dmg.damageType,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (dmg.proximitySeverity != null) {
                                        SeverityChip(dmg.proximitySeverity)
                                    }
                                    Text(
                                        "×${dmg.count}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "%.0f%%".format(dmg.avgConfidence * 100),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "No road damage detected across all video frames",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (item.status == "IN_REVIEW") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        "AI analysis in progress...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    if (item.hasVideo) "Analysis will start automatically after upload" else "No video uploaded yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Re-run detection — available for any survey with video
            if (item.hasVideo && item.status != "IN_REVIEW") {
                HorizontalDivider()
                when {
                    reRunState.success -> Text(
                        "Detection re-queued. Refresh the map once status returns to APPROVED.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    reRunState.error != null -> Text(
                        "Failed: ${reRunState.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Button(
                        onClick  = { viewModel.reRunSurveyDetection(item.id) },
                        enabled  = !reRunState.loading,
                        modifier = Modifier.fillMaxWidth(),
                        shape    = RoundedCornerShape(8.dp),
                        colors   = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor   = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        if (reRunState.loading) {
                            CircularProgressIndicator(
                                modifier    = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color       = MaterialTheme.colorScheme.primaryContainer
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Re-run Detection", fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Issue manual warning to citizen
            HorizontalDivider()
            when {
                warnState.success -> Text(
                    "Warning sent to citizen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                warnState.error != null -> Text(
                    "Failed to send warning: ${warnState.error}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                else -> OutlinedButton(
                    onClick  = { showWarnDialog = true },
                    enabled  = !warnState.loading,
                    modifier = Modifier.fillMaxWidth(),
                    shape    = RoundedCornerShape(8.dp),
                    colors   = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border   = ButtonDefaults.outlinedButtonBorder(enabled = !warnState.loading).copy(
                        brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.error)
                    )
                ) {
                    if (warnState.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Issue Warning to Citizen", fontWeight = FontWeight.Medium)
                }
            }

        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SurveyVideosSheet(
    surveyId: String,
    onDismiss: () -> Unit,
    viewModel: AdminViewModel
) {
    val videosState by viewModel.surveyVideosState.collectAsStateWithLifecycle()
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(surveyId) { viewModel.loadSurveyVideos(surveyId) }
    DisposableEffect(Unit) { onDispose { viewModel.clearSurveyVideos() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Recordings (${videosState.urls.size})",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider()

            when {
                videosState.loading -> {
                    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("Loading_Animation.json"))
                    val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever)
                    Box(
                        modifier         = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LottieAnimation(composition, { progress }, modifier = Modifier.size(170.dp))
                    }
                }
                videosState.error != null -> {
                    Text(
                        "Failed to load videos: ${videosState.error}",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                videosState.urls.isEmpty() -> {
                    Box(
                        modifier         = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No recordings available", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    videosState.urls.sortedWith(compareBy { it }).forEachIndexed { index, url ->
                        RemoteVideoChunkPlayer(index = index + 1, url = url)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SurveyAnalyzedVideosSheet(
    surveyId: String,
    onDismiss: () -> Unit,
    viewModel: AdminViewModel
) {
    val videosState by viewModel.surveyAnalyzedVideosState.collectAsStateWithLifecycle()
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(surveyId) { viewModel.loadSurveyAnalyzedVideos(surveyId) }
    DisposableEffect(Unit) { onDispose { viewModel.clearSurveyAnalyzedVideos() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "AI Analyzed Videos (${videosState.urls.size})",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider()

            when {
                videosState.loading -> {
                    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("Loading_Animation.json"))
                    val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever)
                    Box(
                        modifier         = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LottieAnimation(composition, { progress }, modifier = Modifier.size(170.dp))
                    }
                }
                videosState.error != null -> {
                    Text(
                        "Failed to load analyzed videos: ${videosState.error}",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                videosState.urls.isEmpty() -> {
                    Box(
                        modifier         = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No analyzed videos available yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    videosState.urls.sortedWith(compareBy { it }).forEachIndexed { index, url ->
                        RemoteVideoChunkPlayer(index = index + 1, url = url)
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteVideoChunkPlayer(index: Int, url: String) {
    val context = LocalContext.current
    val player  = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            prepare()
        }
    }
    DisposableEffect(url) { onDispose { player.release() } }

    var showFullscreen by remember { mutableStateOf(false) }

    Card(
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp),
        shape     = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "Video $index",
                style      = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(8.dp))
            AndroidView(
                factory  = { ctx ->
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
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties       = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                val fullPlayer = remember {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                        seekTo(player.currentPosition)
                        prepare()
                        playWhenReady = player.isPlaying
                    }
                }
                DisposableEffect(Unit) { onDispose { fullPlayer.release() } }
                AndroidView(
                    factory  = { ctx ->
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
}

@Composable
private fun SeverityChip(severity: String) {
    val (bg, fg) = when (severity) {
        "CRITICAL" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        "HIGH"     -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        "MEDIUM"   -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else       -> MaterialTheme.colorScheme.primaryContainer to BrandBlue
    }
    Surface(color = bg, shape = MaterialTheme.shapes.extraSmall) {
        Text(
            severity,
            modifier   = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = fg,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SurveyStatusBadge(status: String) {
    val containerColor = if (status == "REJECTED")
        MaterialTheme.colorScheme.errorContainer
    else
        MaterialTheme.colorScheme.primaryContainer
    val textColor = if (status == "REJECTED")
        MaterialTheme.colorScheme.error
    else
        BrandBlue
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            status.replace("_", " "),
            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SurveyDetailRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
