package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import com.example.roaddamageapp.ui.theme.BrandBlue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminComplaintDetailSheet(
    item: AdminSubmissionItem,
    onDismiss: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val detailState by viewModel.complaintDetailState.collectAsStateWithLifecycle()
    val reRunState  by viewModel.reRunState.collectAsStateWithLifecycle()
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullscreenImg        by remember { mutableStateOf(false) }
    var showFullscreenAnnotated  by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        viewModel.loadComplaintDetail(item.id)
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearComplaintDetail()
            viewModel.clearReRunState()
        }
    }

    val photoUrl = item.mediaUrl
    if (showFullscreenImg && photoUrl != null) {
        FullscreenImageDialog(url = photoUrl, onDismiss = { showFullscreenImg = false })
    }

    val annotatedUrl = item.detection?.annotatedImageUrl
    if (showFullscreenAnnotated && annotatedUrl != null) {
        FullscreenImageDialog(url = annotatedUrl, onDismiss = { showFullscreenAnnotated = false })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: title + status chip
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top
            ) {
                Text(
                    item.title,
                    style    = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                StatusBadge(item.status)
            }

            // Submitter email (the identifier key)
            Text(
                item.submittedBy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // Meta row
            val date = remember(item.submittedAt) {
                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                    .format(Date(item.submittedAt))
            }
            LabelValueRow("Damage type", item.damageType ?: "—")
            LabelValueRow("Submitted",   date)
            if (item.latitude != null && item.longitude != null) {
                LabelValueRow("Location", "%.5f, %.5f".format(item.latitude, item.longitude))
            }

            // Description from detail (richer than the list item)
            val description = detailState.detail?.description ?: ""
            if (description.isNotBlank()) {
                HorizontalDivider()
                Text(
                    "Description",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }

            // Photo
            if (item.hasPhoto) {
                HorizontalDivider()
                Text(
                    "Photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (photoUrl != null) {
                    val ctx = LocalContext.current
                    AsyncImage(
                        model              = ImageRequest.Builder(ctx)
                            .data(photoUrl)
                            .memoryCacheKey(photoUrl.substringBefore('?'))
                            .diskCacheKey(photoUrl.substringBefore('?'))
                            .crossfade(300)
                            .build(),
                        contentDescription = "Complaint photo",
                        contentScale       = ContentScale.Crop,
                        modifier           = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showFullscreenImg = true }
                    )
                } else {
                    Text(
                        "Photo unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                if (detection.detected) {
                    detection.annotatedImageUrl?.let { url ->
                        val ctx = LocalContext.current
                        AsyncImage(
                            model              = ImageRequest.Builder(ctx)
                                .data(url)
                                .memoryCacheKey(url.substringBefore('?'))
                                .diskCacheKey(url.substringBefore('?'))
                                .crossfade(300)
                                .build(),
                            contentDescription = "AI annotated image",
                            contentScale       = ContentScale.Crop,
                            modifier           = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showFullscreenAnnotated = true }
                        )
                    }
                    LabelValueRow("Damage Found", "Yes")
                    LabelValueRow("Type", detection.bestDamageType ?: "Unknown")
                    LabelValueRow(
                        "Severity",
                        detection.proximitySeverity ?: detection.severity ?: "Unknown"
                    )
                    LabelValueRow(
                        "Confidence",
                        "%.0f%%".format((detection.bestConfidence ?: 0f) * 100)
                    )
                    LabelValueRow("Detections", "${detection.detectionCount}")
                } else {
                    Text(
                        "No road damage detected by AI model",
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
                    if (item.hasPhoto) "Analysis not available" else "No photo — analysis skipped",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Re-run detection — only when there's a photo and not currently processing
            if (item.hasPhoto && item.status != "IN_REVIEW") {
                HorizontalDivider()
                when {
                    reRunState.success -> Text(
                        "Detection re-queued. Results will update shortly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    reRunState.error != null -> Text(
                        "Failed: ${reRunState.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Button(
                        onClick  = { viewModel.reRunComplaintDetection(item.id) },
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

        }
    }
}

@Composable
internal fun FullscreenImageDialog(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties       = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress      = true,
            dismissOnClickOutside   = false
        )
    ) {
        var scale  by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val ctx    = LocalContext.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        val maxX = (size.width  * (scale - 1f)) / 2f
                        val maxY = (size.height * (scale - 1f)) / 2f
                        offset = Offset(
                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    }
                }
        ) {
            AsyncImage(
                model              = ImageRequest.Builder(ctx)
                    .data(url)
                    .memoryCacheKey(url.substringBefore('?'))
                    .diskCacheKey(url.substringBefore('?'))
                    .crossfade(true)
                    .build(),
                contentDescription = "Fullscreen image",
                contentScale       = ContentScale.Fit,
                modifier           = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX       = scale,
                        scaleY       = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
            IconButton(
                onClick  = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@Composable
private fun LabelValueRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun StatusBadge(status: String) {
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
