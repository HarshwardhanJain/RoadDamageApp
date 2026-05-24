package com.example.roaddamageapp.ui.citizen.complaint

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.example.roaddamageapp.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.data.local.entity.ComplaintEntity
import com.example.roaddamageapp.data.local.entity.SurveyEntity
import com.example.roaddamageapp.ui.citizen.survey.SurveyViewModel
import com.example.roaddamageapp.ui.theme.BrandBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintListScreen(
    onNewComplaint: () -> Unit,
    onBack: (() -> Unit)? = null,
    initialTab: Int = 0,
    onViewOnMap: ((Double, Double) -> Unit)? = null,
    onViewTrackOnMap: ((Long) -> Unit)? = null,
    onEditComplaint: ((Long) -> Unit)? = null,
    onEditCourse: ((Long) -> Unit)? = null,
    viewModel: ComplaintViewModel = hiltViewModel(),
    courseViewModel: SurveyViewModel = hiltViewModel()
) {
    val complaints     by viewModel.complaints.collectAsStateWithLifecycle()
    val courses        by courseViewModel.courses.collectAsStateWithLifecycle()
    val uploadStatuses by courseViewModel.courseUploadStatuses.collectAsStateWithLifecycle()
    val uiState        by viewModel.uiState.collectAsStateWithLifecycle()
    val deleteError    by courseViewModel.deleteError.collectAsStateWithLifecycle()
    var searchQuery    by remember { mutableStateOf("") }
    var selectedTab    by remember { mutableIntStateOf(initialTab) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Show delete errors from either ViewModel as a Snackbar
    LaunchedEffect(uiState.error) {
        uiState.error?.let { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
            viewModel.clearError()
        }
    }
    LaunchedEffect(deleteError) {
        deleteError?.let { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
            courseViewModel.clearDeleteError()
        }
    }

    // Poll AI review results while the screen is visible; stop when it leaves composition
    LaunchedEffect(Unit) {
        viewModel.startSyncPolling()
        courseViewModel.startSyncPolling()
    }
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopSyncPolling()
            courseViewModel.stopSyncPolling()
        }
    }

    val filteredComplaints = remember(complaints, searchQuery) {
        if (searchQuery.isBlank()) complaints
        else complaints.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredCourses = remember(courses, searchQuery) {
        if (searchQuery.isBlank()) courses
        else courses.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Submissions", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (onBack != null) {
                        androidx.compose.material3.TextButton(onClick = onBack) { Text("Back") }
                    }
                },
                actions = {
                    TextButton(onClick = {
                        viewModel.refresh()
                        courseViewModel.refresh()
                    }) { Text("Refresh") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Complaints / Surveys tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Color.Black
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "Complaints",
                            fontWeight = if (selectedTab == 0) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            "Surveys",
                            fontWeight = if (selectedTab == 1) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
            }

            // Search + filter row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (selectedTab == 0) "Search complaints..." else "Search surveys...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.search),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = BrandBlue
                    )
                )
            }

            // Content
            if (selectedTab == 0) {
                if (filteredComplaints.isEmpty()) {
                    ComplaintsEmptyState()
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredComplaints, key = { it.id }) { complaint ->
                            ComplaintCard(
                                complaint = complaint,
                                onDelete  = { viewModel.deleteComplaint(it) },
                                onViewOnMap = onViewOnMap,
                                onEdit    = onEditComplaint,
                                onRetry   = { viewModel.retryUpload(it) }
                            )
                        }
                    }
                }
            } else {
                if (filteredCourses.isEmpty()) {
                    SurveyEmptyState()
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCourses, key = { it.id }) { course ->
                            SurveyCard(
                                course        = course,
                                uploadStatus  = uploadStatuses[course.id],
                                onDelete      = { courseViewModel.deleteSurvey(it) },
                                onViewTrackOnMap = onViewTrackOnMap,
                                onEdit        = onEditCourse
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComplaintsEmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(R.drawable.map_flag),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = BrandBlue
            )
            Spacer(Modifier.height(16.dp))
            Text("No Complaints Yet", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap + to report a road issue",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SurveyEmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(R.drawable.track),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = BrandBlue
            )
            Spacer(Modifier.height(16.dp))
            Text("No Surveys Yet", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap + to start a road survey",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ComplaintCard(
    complaint: ComplaintEntity,
    onDelete: (ComplaintEntity) -> Unit,
    onViewOnMap: ((Double, Double) -> Unit)?,
    onEdit: ((Long) -> Unit)?,
    onRetry: ((ComplaintEntity) -> Unit)? = null
) {
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(complaint.createdAt))

    var expanded by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Complaint", fontWeight = FontWeight.SemiBold) },
            text = { Text("Are you sure you want to delete \"${complaint.title}\"? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(complaint)
                    showDeleteDialog = false
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = Color.Black)
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { expanded = !expanded },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // ── Collapsed row (matches admin card layout) ─────────────────────
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Type icon badge
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        painter            = painterResource(id = R.drawable.camera),
                        contentDescription = null,
                        modifier           = Modifier.padding(6.dp).size(16.dp),
                        tint               = BrandBlue
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Content column — each row pairs left text with right chip
                Column(modifier = Modifier.weight(1f)) {
                    // Row 1: title ←→ upload status
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            complaint.title,
                            fontWeight = FontWeight.SemiBold,
                            style      = MaterialTheme.typography.bodyMedium,
                            maxLines   = if (expanded) Int.MAX_VALUE else 1,
                            overflow   = TextOverflow.Ellipsis,
                            modifier   = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        UploadStatusChip(complaint.uploadStatus)
                    }
                    // Row 2: description (no chip)
                    if (complaint.description.isNotBlank()) {
                        Text(
                            complaint.description,
                            style    = MaterialTheme.typography.bodySmall,
                            color    = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Row 3: date ←→ AI result
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            date,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ReviewResultChip(complaint.reviewStatus)
                    }
                }

                Spacer(Modifier.width(8.dp))

                Icon(
                    imageVector        = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint               = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier           = Modifier.size(18.dp)
                )
            }

            // ── Expanded actions ──────────────────────────────────────────────
            AnimatedVisibility(
                visible = expanded,
                enter   = expandVertically(),
                exit    = shrinkVertically()
            ) {
                Column(
                    modifier            = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Details button
                        if (onEdit != null) {
                            Button(
                                onClick        = { onEdit(complaint.id) },
                                modifier       = Modifier.weight(1f),
                                shape          = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors         = ButtonDefaults.buttonColors(
                                    containerColor = BrandBlue,
                                    contentColor   = Color.White
                                )
                            ) {
                                Icon(
                                    painter            = painterResource(id = R.drawable.detail),
                                    contentDescription = null,
                                    modifier           = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Details", fontSize = 13.sp)
                            }
                        }

                        // Map button
                        if (onViewOnMap != null && complaint.latitude != 0.0 && complaint.longitude != 0.0) {
                            Button(
                                onClick        = { onViewOnMap(complaint.latitude, complaint.longitude) },
                                modifier       = Modifier.weight(1f),
                                shape          = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors         = ButtonDefaults.buttonColors(
                                    containerColor = BrandBlue,
                                    contentColor   = Color.White
                                )
                            ) {
                                Icon(
                                    painter            = painterResource(id = R.drawable.map_flag),
                                    contentDescription = null,
                                    modifier           = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Map", fontSize = 13.sp)
                            }
                        }

                        // Delete button
                        Button(
                            onClick        = { showDeleteDialog = true },
                            modifier       = Modifier.weight(1f),
                            shape          = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors         = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor   = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Icon(
                                painter            = painterResource(id = R.drawable.delete),
                                contentDescription = null,
                                modifier           = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", fontSize = 13.sp)
                        }

                        // Retry button — only shown when upload failed
                        if (complaint.uploadStatus == "FAILED" && onRetry != null) {
                            Button(
                                onClick        = { onRetry(complaint) },
                                modifier       = Modifier.weight(1f),
                                shape          = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors         = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor   = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            ) {
                                Icon(
                                    imageVector        = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    modifier           = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Retry", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurveyCard(
    course: SurveyEntity,
    uploadStatus: String?,
    onDelete: (SurveyEntity) -> Unit,
    onViewTrackOnMap: ((Long) -> Unit)?,
    onEdit: ((Long) -> Unit)?
) {
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(course.createdAt))

    var expanded by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Survey", fontWeight = FontWeight.SemiBold) },
            text = { Text("Are you sure you want to delete \"${course.name}\" and all its recorded data?") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(course)
                    showDeleteDialog = false
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = Color.Black)
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { expanded = !expanded },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // ── Collapsed row (matches admin card layout) ─────────────────────
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Type icon badge
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        painter            = painterResource(id = R.drawable.video),
                        contentDescription = null,
                        modifier           = Modifier.padding(6.dp).size(16.dp),
                        tint               = BrandBlue
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Content column — name paired with upload chip, date paired with AI result
                Column(modifier = Modifier.weight(1f)) {
                    // Row 1: name ←→ upload status
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            course.name,
                            fontWeight = FontWeight.SemiBold,
                            style      = MaterialTheme.typography.bodyMedium,
                            maxLines   = if (expanded) Int.MAX_VALUE else 1,
                            overflow   = TextOverflow.Ellipsis,
                            modifier   = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (uploadStatus != null) SurveyUploadChip(uploadStatus)
                    }
                    // Row 2: description (no chip)
                    if (course.description.isNotBlank()) {
                        Text(
                            course.description,
                            style    = MaterialTheme.typography.bodySmall,
                            color    = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Row 3: date ←→ AI result (once available)
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            date,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SurveyReviewChip(course.reviewStatus)
                    }
                }

                Spacer(Modifier.width(8.dp))

                Icon(
                    imageVector        = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint               = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier           = Modifier.size(18.dp)
                )
            }

            // ── Expanded actions ──────────────────────────────────────────────
            AnimatedVisibility(
                visible = expanded,
                enter   = expandVertically(),
                exit    = shrinkVertically()
            ) {
                Column(
                    modifier            = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Details button
                        if (onEdit != null) {
                            Button(
                                onClick        = { onEdit(course.id) },
                                modifier       = Modifier.weight(1f),
                                shape          = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors         = ButtonDefaults.buttonColors(
                                    containerColor = BrandBlue,
                                    contentColor   = Color.White
                                )
                            ) {
                                Icon(
                                    painter            = painterResource(id = R.drawable.detail),
                                    contentDescription = null,
                                    modifier           = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Details", fontSize = 13.sp)
                            }
                        }
                        // Track button
                        if (onViewTrackOnMap != null) {
                            Button(
                                onClick        = { onViewTrackOnMap(course.id) },
                                modifier       = Modifier.weight(1f),
                                shape          = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors         = ButtonDefaults.buttonColors(
                                    containerColor = BrandBlue,
                                    contentColor   = Color.White
                                )
                            ) {
                                Icon(
                                    painter            = painterResource(id = R.drawable.track),
                                    contentDescription = null,
                                    modifier           = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Track", fontSize = 13.sp)
                            }
                        }
                        // Delete button
                        Button(
                            onClick        = { showDeleteDialog = true },
                            modifier       = Modifier.weight(1f),
                            shape          = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors         = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor   = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Icon(
                                painter            = painterResource(id = R.drawable.delete),
                                contentDescription = null,
                                modifier           = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadStatusChip(status: String) {
    val label = when (status) {
        "SUBMITTED" -> "Uploaded"
        "UPLOADING" -> "Uploading…"
        "FAILED"    -> "Failed"
        else        -> "Pending"
    }
    val containerColor = if (status == "FAILED")
        MaterialTheme.colorScheme.errorContainer
    else
        MaterialTheme.colorScheme.primaryContainer
    val textColor = if (status == "FAILED")
        MaterialTheme.colorScheme.error
    else
        BrandBlue
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ReviewResultChip(status: String) {
    val label = when (status) {
        "OPEN"      -> "Open"
        "IN_REVIEW" -> "In Review"
        "APPROVED"  -> "AI: Approved"
        "REJECTED"  -> "AI: Rejected"
        else        -> return
    }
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
            label,
            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SurveyUploadChip(status: String) {
    val label = if (status == "UPLOADED") "Uploaded" else "Uploading…"
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = BrandBlue,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SurveyReviewChip(status: String) {
    val label          = when (status) {
        "IN_REVIEW" -> "In Review"
        "APPROVED"  -> "AI: Approved"
        "REJECTED"  -> "AI: Rejected"
        else        -> "Open"
    }
    val containerColor = if (status == "REJECTED") MaterialTheme.colorScheme.errorContainer
                         else MaterialTheme.colorScheme.primaryContainer
    val textColor      = if (status == "REJECTED") MaterialTheme.colorScheme.error
                         else BrandBlue
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            modifier   = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style      = MaterialTheme.typography.labelSmall,
            color      = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
