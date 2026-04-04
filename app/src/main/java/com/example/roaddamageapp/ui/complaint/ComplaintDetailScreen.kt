package com.example.roaddamageapp.ui.complaint

import android.net.Uri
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
    val complaint = complaints.firstOrNull { it.id == complaintId }

    if (complaint == null) {
        FullScreenLoading()
        return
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
                    TextButton(onClick = onBack) { Text("Back") }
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
            // Location + date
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

            // Damage type
            Text("Damage Type", style = MaterialTheme.typography.labelLarge)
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

            // Title
            OutlinedTextField(
                value         = complaint.title,
                onValueChange = {},
                label         = { Text("Title") },
                readOnly      = true,
                singleLine    = true,
                modifier      = Modifier.fillMaxWidth()
            )

            // Description
            OutlinedTextField(
                value         = complaint.description,
                onValueChange = {},
                label         = { Text("Description") },
                readOnly      = true,
                minLines      = 3,
                modifier      = Modifier.fillMaxWidth()
            )

            // Photo — view only, tap to fullscreen
            val photoFile = complaint.localMediaPath?.let { File(it) }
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
