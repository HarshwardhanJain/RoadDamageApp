package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.StatusWarning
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
    val detailState      by viewModel.complaintDetailState.collectAsStateWithLifecycle()
    val reRunState       by viewModel.reRunState.collectAsStateWithLifecycle()
    val warnState        by viewModel.warnState.collectAsStateWithLifecycle()
    val warnPreviewState by viewModel.warnPreviewState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullscreenImg        by remember { mutableStateOf(false) }
    var showFullscreenAnnotated  by remember { mutableStateOf(false) }
    var showWarnDialog           by remember { mutableStateOf(false) }

    val userSubmissions = remember(submissionsState.items, item.submittedBy) {
        submissionsState.items.filter { it.submittedBy == item.submittedBy }
    }

    LaunchedEffect(item.id) {
        viewModel.loadComplaintDetail(item.id)
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearComplaintDetail()
            viewModel.clearReRunState()
            viewModel.clearWarnState()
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
internal fun IssueWarnDialog(
    userSubmissions : List<AdminSubmissionItem>,
    preSelectedId   : String,
    preSelectedType : String,
    previewLoading  : Boolean,
    previewMessage  : String,
    previewError    : String?,
    onGenerate      : (sourceType: String, sourceId: String) -> Unit,
    onDismiss       : () -> Unit,
    onConfirm       : (sourceType: String, sourceId: String, message: String) -> Unit
) {
    val allItems = remember(userSubmissions, preSelectedId) {
        userSubmissions.ifEmpty {
            // fallback: only the current item if submissions haven't loaded yet
            emptyList()
        }
    }

    var selectedItem by remember(preSelectedId, userSubmissions) {
        mutableStateOf(userSubmissions.firstOrNull { it.id == preSelectedId })
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var messageText      by remember(previewMessage) { mutableStateOf(TextFieldValue(previewMessage)) }

    // Keep message in sync when Groq returns a new value
    LaunchedEffect(previewMessage) {
        if (previewMessage.isNotBlank()) messageText = TextFieldValue(previewMessage)
    }

    val canSend = selectedItem != null && messageText.text.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties       = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier  = Modifier
                .fillMaxWidth(0.93f)
                .wrapContentHeight(),
            shape     = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp),
            colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // ── Header ─────────────────────────────────────────────────
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier         = Modifier
                            .size(40.dp)
                            .background(StatusWarning.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector       = Icons.Default.Warning,
                            contentDescription = null,
                            tint              = StatusWarning,
                            modifier          = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            "Issue Official Warning",
                            fontWeight = FontWeight.Bold,
                            fontSize   = 17.sp,
                            color      = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Citizen will be notified in their alerts",
                            fontSize = 12.sp,
                            color    = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // ── Submission selector ────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Reference Submission",
                        fontSize   = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExposedDropdownMenuBox(
                        expanded        = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value            = selectedItem?.title ?: "Select a submission…",
                            onValueChange    = {},
                            readOnly         = true,
                            trailingIcon     = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownExpanded) },
                            modifier         = Modifier.fillMaxWidth().menuAnchor(),
                            shape            = RoundedCornerShape(10.dp),
                            singleLine       = true
                        )
                        ExposedDropdownMenu(
                            expanded        = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            if (allItems.isEmpty()) {
                                DropdownMenuItem(
                                    text    = { Text("No submissions found", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    onClick = { dropdownExpanded = false }
                                )
                            } else {
                                allItems.forEach { sub ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(sub.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                                Text(
                                                    "${sub.type.name.lowercase().replaceFirstChar { it.uppercase() }}  ·  ${sub.status}",
                                                    fontSize = 11.sp,
                                                    color    = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedItem     = sub
                                            dropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Selected submission detail chip row
                    selectedItem?.let { sub ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SuggestionChip(
                                onClick = {},
                                label   = { Text(sub.type.name, fontSize = 11.sp) },
                                shape   = RoundedCornerShape(6.dp)
                            )
                            SuggestionChip(
                                onClick = {},
                                label   = { Text(sub.status, fontSize = 11.sp) },
                                shape   = RoundedCornerShape(6.dp)
                            )
                            sub.damageType?.let { dt ->
                                SuggestionChip(
                                    onClick = {},
                                    label   = { Text(dt, fontSize = 11.sp) },
                                    shape   = RoundedCornerShape(6.dp)
                                )
                            }
                        }
                    }
                }

                // ── Warning message ────────────────────────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            "Warning Message",
                            fontSize   = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color      = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Generate button
                        FilledTonalButton(
                            onClick  = {
                                selectedItem?.let { sub ->
                                    onGenerate(sub.type.name, sub.id)
                                }
                            },
                            enabled  = selectedItem != null && !previewLoading,
                            shape    = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            if (previewLoading) {
                                CircularProgressIndicator(
                                    modifier    = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Generating…", fontSize = 12.sp)
                            } else {
                                Icon(
                                    imageVector       = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier          = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Generate with AI", fontSize = 12.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value         = messageText,
                        onValueChange = { messageText = it },
                        placeholder   = { Text("Write the warning message or generate with AI…") },
                        modifier      = Modifier.fillMaxWidth(),
                        shape         = RoundedCornerShape(10.dp),
                        minLines      = 4,
                        maxLines      = 8
                    )

                    previewError?.let {
                        Text(
                            "AI generation failed: $it",
                            fontSize = 11.sp,
                            color    = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // ── Actions ────────────────────────────────────────────────
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape   = RoundedCornerShape(10.dp)
                    ) { Text("Cancel") }

                    Button(
                        onClick  = {
                            selectedItem?.let { sub ->
                                onConfirm(sub.type.name, sub.id, messageText.text.trim())
                            }
                        },
                        enabled  = canSend,
                        shape    = RoundedCornerShape(10.dp),
                        colors   = ButtonDefaults.buttonColors(containerColor = StatusWarning)
                    ) {
                        Text("Send Warning", fontWeight = FontWeight.SemiBold)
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
