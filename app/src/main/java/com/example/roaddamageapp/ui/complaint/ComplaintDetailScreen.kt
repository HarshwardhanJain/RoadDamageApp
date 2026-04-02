package com.example.roaddamageapp.ui.complaint

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.course.CourseViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.roaddamageapp.util.FileHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DAMAGE_TYPES = listOf("Longitudinal Crack", "Lateral Crack", "Alligator Crack", "Pothole")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComplaintDetailScreen(
    complaintId: Long,
    onBack: () -> Unit,
    onHasChanges: (Boolean) -> Unit = {},
    onRegisterSaveAction: ((() -> Unit)?) -> Unit = {},
    viewModel: ComplaintViewModel = hiltViewModel(),
    courseViewModel: CourseViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val complaints by viewModel.complaints.collectAsStateWithLifecycle()
    val courses    by courseViewModel.courses.collectAsStateWithLifecycle()
    val complaint = complaints.firstOrNull { it.id == complaintId }

    if (complaint == null) {
        FullScreenLoading()
        return
    }

    val isEditable = complaint.uploadStatus in listOf("PENDING", "FAILED") ||
        (complaint.uploadStatus == "SUBMITTED" && complaint.reviewStatus in listOf("PENDING", "OPEN"))

    var title       by remember(complaint.id) { mutableStateOf(complaint.title) }
    var description by remember(complaint.id) { mutableStateOf(complaint.description) }
    var damageType  by remember(complaint.id) { mutableStateOf(complaint.damageType) }
    var photoPath   by remember(complaint.id) { mutableStateOf(complaint.localMediaPath) }
    // Keep the actual File reference so absolutePath is used (not URI path component)
    val capturedFile = remember { mutableStateOf<File?>(null) }
    var showPhotoFullscreen by remember { mutableStateOf(false) }

    val hasChanges = title != complaint.title ||
        description != complaint.description ||
        damageType  != complaint.damageType  ||
        photoPath   != complaint.localMediaPath

    val isDuplicateTitle = remember(title, complaints, courses) {
        val trimmed = title.trim()
        trimmed.isNotBlank() && (
            complaints.any { it.title.trim().equals(trimmed, ignoreCase = true) && it.id != complaintId } ||
            courses.any    { it.name.trim().equals(trimmed, ignoreCase = true) }
        )
    }

    var showDiscardDialog by remember { mutableStateOf(false) }

    LaunchedEffect(hasChanges) { onHasChanges(hasChanges) }

    // Register the save action so the shell's bottom sheet can trigger it
    SideEffect {
        onRegisterSaveAction {
            viewModel.updateComplaint(
                complaint, title, description, damageType,
                if (photoPath != complaint.localMediaPath) photoPath else null
            )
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

    val date = remember(complaint.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(complaint.createdAt))
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) photoPath = capturedFile.value?.absolutePath
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = FileHelper.newComplaintPhotoFile(context)
            capturedFile.value = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            cameraLauncher.launch(uri)
        }
    }

    fun launchCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val file = FileHelper.newComplaintPhotoFile(context)
            capturedFile.value = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            cameraLauncher.launch(uri)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Edit Complaint") },
                navigationIcon = {
                    TextButton(onClick = { handleBack() }) { Text("Back") }
                },
                actions = {
                    if (isEditable) {
                        TextButton(
                            onClick = {
                                viewModel.updateComplaint(
                                    complaint, title, description, damageType,
                                    if (photoPath != complaint.localMediaPath) photoPath else null
                                )
                                onBack()
                            },
                            enabled = hasChanges && !isDuplicateTitle
                        ) {
                            Text("Save", fontWeight = FontWeight.SemiBold)
                        }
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
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Location + date (read-only card)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Submitted: $date", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                    if (complaint.latitude != 0.0 && complaint.longitude != 0.0) {
                        Text(
                            "Location: ${"%.5f".format(complaint.latitude)}, ${"%.5f".format(complaint.longitude)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black
                        )
                    }
                }
            }

            // Status badges
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadgeDetail(complaint.uploadStatus, isUpload = true)
                StatusBadgeDetail(complaint.reviewStatus, isUpload = false)
            }

            // Damage type
            Text("Damage Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement   = Arrangement.spacedBy(4.dp)
            ) {
                DAMAGE_TYPES.forEach { type ->
                    FilterChip(
                        selected = damageType == type,
                        onClick  = { if (isEditable) damageType = type },
                        label    = { Text(type) }
                    )
                }
            }

            // Title
            OutlinedTextField(
                value          = title,
                onValueChange  = { if (isEditable) title = it },
                label          = { Text("Title *") },
                readOnly       = !isEditable,
                singleLine     = true,
                isError        = isDuplicateTitle,
                supportingText = if (isDuplicateTitle) {
                    { Text("Title already in use") }
                } else null,
                modifier       = Modifier.fillMaxWidth()
            )

            // Description
            OutlinedTextField(
                value         = description,
                onValueChange = { if (isEditable) description = it },
                label         = { Text("Description") },
                readOnly      = !isEditable,
                minLines      = 3,
                modifier      = Modifier.fillMaxWidth()
            )

            // Photo section
            val photoFile = photoPath?.let { File(it) }
            if (photoFile != null && photoFile.exists()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.fromFile(photoFile))
                        .crossfade(true)
                        .build(),
                    contentDescription = "Complaint photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPhotoFullscreen = true }
                )

                if (showPhotoFullscreen) {
                    Dialog(
                        onDismissRequest = { showPhotoFullscreen = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                                .clickable { showPhotoFullscreen = false },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(Uri.fromFile(photoFile))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Complaint photo fullscreen",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                if (isEditable) {
                    OutlinedButton(
                        onClick  = { launchCamera() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Change Photo") }
                }
            } else {
                if (isEditable) {
                    OutlinedButton(
                        onClick  = { launchCamera() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Photo") }
                } else {
                    Text(
                        "No photo attached",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadgeDetail(status: String, isUpload: Boolean) {
    val (bgColor, label) = if (isUpload) {
        when (status) {
            "SUBMITTED" -> MaterialTheme.colorScheme.secondaryContainer to "Uploaded"
            "PENDING"   -> MaterialTheme.colorScheme.surfaceVariant to "Pending Upload"
            "FAILED"    -> MaterialTheme.colorScheme.errorContainer to "Upload Failed"
            else        -> MaterialTheme.colorScheme.surfaceVariant to status
        }
    } else {
        when (status) {
            "RESOLVED"  -> MaterialTheme.colorScheme.secondaryContainer to "Resolved"
            "REJECTED"  -> MaterialTheme.colorScheme.errorContainer to "Rejected"
            "IN_REVIEW" -> MaterialTheme.colorScheme.tertiaryContainer to "In Review"
            "OPEN"      -> MaterialTheme.colorScheme.primaryContainer to "Open"
            else        -> MaterialTheme.colorScheme.surfaceVariant to status
        }
    }
    Surface(color = bgColor, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}
