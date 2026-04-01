package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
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
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullscreenImg by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        viewModel.loadComplaintDetail(item.id)
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearComplaintDetail() }
    }

    if (showFullscreenImg && detailState.detail?.mediaUrl != null) {
        Dialog(
            onDismissRequest = { showFullscreenImg = false },
            properties       = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress      = true,
                dismissOnClickOutside   = false
            )
        ) {
            var scale     by remember { mutableStateOf(1f) }
            var offset    by remember { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            // Clamp pan so the image can't be dragged beyond its edges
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
                    model              = detailState.detail!!.mediaUrl,
                    contentDescription = "Complaint photo fullscreen",
                    contentScale       = ContentScale.Fit,
                    modifier           = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX        = scale,
                            scaleY        = scale,
                            translationX  = offset.x,
                            translationY  = offset.y
                        )
                )
                IconButton(
                    onClick  = { showFullscreenImg = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close",
                        tint               = Color.White
                    )
                }
            }
        }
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
                when {
                    detailState.loading -> {
                        val composition by rememberLottieComposition(LottieCompositionSpec.Asset("Loading_Animation.json"))
                        val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever)
                        Box(
                            modifier         = Modifier.fillMaxWidth().height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LottieAnimation(composition, { progress }, modifier = Modifier.size(120.dp))
                        }
                    }
                    detailState.detail?.mediaUrl != null -> {
                        AsyncImage(
                            model               = detailState.detail!!.mediaUrl,
                            contentDescription  = "Complaint photo",
                            contentScale        = ContentScale.Crop,
                            modifier            = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clickable { showFullscreenImg = true }
                        )
                    }
                    else -> {
                        Text(
                            "Photo unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        AsyncImage(
                            model              = url,
                            contentDescription = "AI annotated image",
                            contentScale       = ContentScale.Crop,
                            modifier           = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }
                    LabelValueRow("Damage Found", "Yes")
                    LabelValueRow("Type", detection.bestDamageType ?: "Unknown")
                    LabelValueRow("Severity", detection.severity ?: "Unknown")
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
    val color = when (status) {
        "APPROVED"  -> MaterialTheme.colorScheme.primaryContainer
        "REJECTED"  -> MaterialTheme.colorScheme.errorContainer
        "IN_REVIEW" -> MaterialTheme.colorScheme.tertiaryContainer
        else        -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            status,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style    = MaterialTheme.typography.labelSmall
        )
    }
}
