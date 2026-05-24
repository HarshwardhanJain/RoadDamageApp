package com.example.roaddamageapp.ui.citizen.complaint

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.roaddamageapp.R
import com.example.roaddamageapp.ui.theme.BrandBlue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.components.FullScreenLoading
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
    viewModel: ComplaintViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val complaints by viewModel.complaints.collectAsStateWithLifecycle()
    val serverMediaUrls by viewModel.serverMediaUrls.collectAsStateWithLifecycle()
    val complaint = complaints.firstOrNull { it.id == complaintId }

    if (complaint == null) {
        FullScreenLoading()
        return
    }

    // Fetch server photo URL when no local file exists
    LaunchedEffect(complaint.serverComplaintId, complaint.localMediaPath) {
        if (complaint.localMediaPath == null && complaint.serverComplaintId != null) {
            viewModel.fetchServerMediaUrl(complaint.serverComplaintId)
        }
    }

    var showPhotoFullscreen by remember { mutableStateOf(false) }

    val date = remember(complaint.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(complaint.createdAt))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Complaint Details") },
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
            // Metadata card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetaRow(icon = painterResource(R.drawable.calendar), text = date)
                        if (complaint.reviewStatus.isNotEmpty()) {
                            ReviewStatusBadge(complaint.reviewStatus)
                        }
                    }
                    if (complaint.latitude != 0.0 && complaint.longitude != 0.0) {
                        MetaRow(
                            icon = painterResource(R.drawable.map_flag),
                            text = "${"%.5f".format(complaint.latitude)}, ${"%.5f".format(complaint.longitude)}"
                        )
                    }
                }
            }

            // Damage type
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Damage Type",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement   = Arrangement.spacedBy(4.dp)
                ) {
                    DAMAGE_TYPES.forEach { type ->
                        FilterChip(
                            selected = complaint.damageType == type,
                            onClick  = {},
                            label    = { Text(type) }
                        )
                    }
                }
            }

            // Title & Description — read-only info fields
            InfoField(label = "Title", value = complaint.title)
            InfoField(label = "Description", value = complaint.description, minLines = 3)

            // Photo — tap to fullscreen
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Photo",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.Black
                )
                val photoFile = complaint.localMediaPath?.let { File(it) }
                val serverUrl = complaint.serverComplaintId?.let { serverMediaUrls[it] }
                val photoSource: Any? = when {
                    photoFile != null && photoFile.exists() -> Uri.fromFile(photoFile)
                    serverUrl != null -> serverUrl
                    else -> null
                }
                if (photoSource != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(photoSource)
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
                                        .data(photoSource)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Complaint photo fullscreen",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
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
private fun MetaRow(icon: Painter, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = Color.Black)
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
