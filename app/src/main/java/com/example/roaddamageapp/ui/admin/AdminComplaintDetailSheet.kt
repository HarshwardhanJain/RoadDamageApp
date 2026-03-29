package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val COMPLAINT_STATUSES = listOf("OPEN", "IN_REVIEW", "RESOLVED", "REJECTED")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminComplaintDetailSheet(
    item: AdminSubmissionItem,
    onDismiss: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val detailState by viewModel.complaintDetailState.collectAsStateWithLifecycle()
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showStatusDialog by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        viewModel.loadComplaintDetail(item.id)
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearComplaintDetail() }
    }

    if (showStatusDialog) {
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text("Update Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    COMPLAINT_STATUSES.forEach { status ->
                        OutlinedButton(
                            onClick  = {
                                viewModel.updateComplaintStatus(item.id, status)
                                showStatusDialog = false
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors   = if (item.status == status)
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                ) else ButtonDefaults.outlinedButtonColors()
                        ) { Text(status) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }) { Text("Cancel") }
            }
        )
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
                        Box(
                            modifier            = Modifier.fillMaxWidth().height(200.dp),
                            contentAlignment    = Alignment.Center
                        ) { CircularProgressIndicator() }
                    }
                    detailState.detail?.mediaUrl != null -> {
                        AsyncImage(
                            model               = detailState.detail!!.mediaUrl,
                            contentDescription  = "Complaint photo",
                            contentScale        = ContentScale.Crop,
                            modifier            = Modifier.fillMaxWidth().height(220.dp)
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

            HorizontalDivider()

            Button(
                onClick  = { showStatusDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Change Status") }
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
        "RESOLVED"  -> MaterialTheme.colorScheme.secondaryContainer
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
