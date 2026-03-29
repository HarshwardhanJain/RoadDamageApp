package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.StatusSuccess
import com.example.roaddamageapp.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val STATUS_FILTERS = listOf("OPEN", "IN_REVIEW", "RESOLVED", "REJECTED")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSubmissionsScreen(
    viewModel: AdminViewModel = hiltViewModel()
) {
    val state by viewModel.submissionsState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadSubmissions() }

    // Reset search/filters when leaving this tab
    DisposableEffect(Unit) {
        onDispose { viewModel.setSubmissionsSearch("") }
    }

    var selectedTab    by remember { mutableIntStateOf(0) }
    var searchQuery    by remember { mutableStateOf("") }
    // Separate status filter per tab
    var complaintStatus by remember { mutableStateOf<String?>(null) }
    var surveyStatus    by remember { mutableStateOf<String?>(null) }
    var selectedItem    by remember { mutableStateOf<AdminSubmissionItem?>(null) }

    // Reset search when switching tabs
    LaunchedEffect(selectedTab) { searchQuery = "" }

    val allItems = state.items

    val visibleItems = remember(allItems, selectedTab, searchQuery, complaintStatus, surveyStatus) {
        val typeFilter   = if (selectedTab == 0) SubmissionType.COMPLAINT else SubmissionType.SURVEY
        val statusFilter = if (selectedTab == 0) complaintStatus else surveyStatus

        var list = allItems.filter { it.type == typeFilter }

        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter {
                it.title.lowercase().contains(q) || it.submittedBy.lowercase().contains(q)
            }
        }

        if (statusFilter != null) {
            list = list.filter { it.status == statusFilter }
        }

        list.sortedByDescending { it.submittedAt }
    }

    // Detail sheets
    selectedItem?.let { item ->
        if (item.type == SubmissionType.COMPLAINT) {
            AdminComplaintDetailSheet(item = item, onDismiss = { selectedItem = null })
        } else {
            AdminSurveyDetailSheet(item = item, onDismiss = { selectedItem = null })
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title   = { Text("Submissions", fontWeight = FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { viewModel.loadSubmissions() }) { Text("Refresh") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Complaints / Surveys tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor   = MaterialTheme.colorScheme.surface,
                contentColor     = Color.Black
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick  = { selectedTab = 0 },
                    text     = {
                        Text(
                            "Complaints",
                            fontWeight = if (selectedTab == 0) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick  = { selectedTab = 1 },
                    text     = {
                        Text(
                            "Surveys",
                            fontWeight = if (selectedTab == 1) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
            }

            // Search bar
            OutlinedTextField(
                value         = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder   = {
                    Text(
                        if (selectedTab == 0) "Search complaints…" else "Search surveys…",
                        fontSize = 13.sp
                    )
                },
                leadingIcon   = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier           = Modifier.size(18.dp),
                        tint               = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                },
                singleLine    = true,
                modifier      = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape         = RoundedCornerShape(24.dp),
                colors        = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor      = BrandBlue,
                    unfocusedBorderColor    = MaterialTheme.colorScheme.outline,
                    focusedContainerColor   = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedTextColor        = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor      = MaterialTheme.colorScheme.onSurface,
                    cursorColor             = BrandBlue
                )
            )

            // Status filter chips (per tab)
            val activeStatus = if (selectedTab == 0) complaintStatus else surveyStatus
            LazyRow(
                contentPadding        = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(STATUS_FILTERS) { status ->
                    FilterChip(
                        selected = activeStatus == status,
                        onClick  = {
                            if (selectedTab == 0)
                                complaintStatus = if (complaintStatus == status) null else status
                            else
                                surveyStatus = if (surveyStatus == status) null else status
                        },
                        label    = { Text(status.replace("_", " ")) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            when {
                state.loading -> FullScreenLoading()

                state.error != null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadSubmissions() }) { Text("Retry") }
                    }
                }

                visibleItems.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No ${if (selectedTab == 0) "complaints" else "surveys"} found",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> LazyColumn(
                    contentPadding        = PaddingValues(16.dp),
                    verticalArrangement   = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleItems, key = { "${it.type}_${it.id}" }) { item ->
                        AdminSubmissionCard(
                            item    = item,
                            onClick = { selectedItem = item }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSubmissionCard(
    item: AdminSubmissionItem,
    onClick: () -> Unit
) {
    val now     = System.currentTimeMillis()
    val ageMs   = now - item.submittedAt
    val ageDays = (ageMs / 86_400_000L).toInt()
    val ageColor = when {
        ageDays < 3 -> StatusSuccess
        ageDays < 7 -> StatusWarning
        else        -> MaterialTheme.colorScheme.error
    }
    val ageLabel = when {
        ageDays == 0 -> "Today"
        ageDays == 1 -> "1d ago"
        else         -> "${ageDays}d ago"
    }
    val date = remember(item.submittedAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.submittedAt))
    }

    Card(
        modifier  = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick
            ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {

            // Title + type icon badge
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top
            ) {
                Text(
                    item.title,
                    fontWeight = FontWeight.SemiBold,
                    modifier   = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = if (item.type == SubmissionType.COMPLAINT)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector        = if (item.type == SubmissionType.COMPLAINT)
                            Icons.Default.CameraAlt else Icons.Default.Videocam,
                        contentDescription = null,
                        modifier           = Modifier.padding(4.dp).size(14.dp),
                        tint               = if (item.type == SubmissionType.COMPLAINT)
                            BrandBlue else MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            // Submitter email
            Text(
                item.submittedBy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(6.dp))

            // Status chip + age badge + date
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubmissionStatusChip(item.status)

                Surface(
                    color = ageColor.copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        ageLabel,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style    = MaterialTheme.typography.labelSmall,
                        color    = ageColor
                    )
                }

                Spacer(Modifier.weight(1f))
                Text(
                    date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Bottom row: damage type / "Survey" label + media indicators
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val typeLabel = if (item.type == SubmissionType.COMPLAINT)
                    (item.damageType ?: "Complaint") else "Survey"
                Text(
                    typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.hasPhoto) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = "Has photo",
                        tint               = BrandBlue,
                        modifier           = Modifier.size(14.dp)
                    )
                }
                if (item.hasVideo) {
                    Icon(
                        Icons.Default.Videocam,
                        contentDescription = "Has video",
                        tint               = MaterialTheme.colorScheme.tertiary,
                        modifier           = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SubmissionStatusChip(status: String) {
    val color = when (status) {
        "RESOLVED"  -> MaterialTheme.colorScheme.secondaryContainer
        "REJECTED"  -> MaterialTheme.colorScheme.errorContainer
        "IN_REVIEW" -> MaterialTheme.colorScheme.tertiaryContainer
        else        -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            status.replace("_", " "),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style    = MaterialTheme.typography.labelSmall
        )
    }
}
