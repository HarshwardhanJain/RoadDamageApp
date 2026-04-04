package com.example.roaddamageapp.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.theme.BrandBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val STATUS_FILTERS = listOf("OPEN", "IN_REVIEW", "APPROVED", "REJECTED")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSubmissionsScreen(
    onViewOnMap: ((Double, Double) -> Unit)? = null,
    onViewSurveyOnMap: ((String) -> Unit)? = null,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val state by viewModel.submissionsState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadSubmissions() }

    DisposableEffect(Unit) {
        onDispose { viewModel.setSubmissionsSearch("") }
    }

    var selectedTab     by remember { mutableIntStateOf(0) }
    var searchQuery     by remember { mutableStateOf("") }
    var complaintStatus by remember { mutableStateOf<String?>(null) }
    var surveyStatus    by remember { mutableStateOf<String?>(null) }
    var selectedItem    by remember { mutableStateOf<AdminSubmissionItem?>(null) }

    LaunchedEffect(selectedTab) { searchQuery = "" }

    val allItems = state.items

    // Keep the open detail sheet in sync when polling refreshes the list
    LaunchedEffect(allItems) {
        selectedItem?.let { current ->
            selectedItem = allItems.find { it.id == current.id && it.type == current.type }
        }
    }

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

    // Detail sheets — opened via "View Details" button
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
                        painter = painterResource(id = R.drawable.search),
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
                    contentPadding      = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleItems, key = { "${it.type}_${it.id}" }) { item ->
                        AdminSubmissionCard(
                            item              = item,
                            onViewDetails     = { selectedItem = item },
                            onViewOnMap       = onViewOnMap,
                            onViewSurveyOnMap = onViewSurveyOnMap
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
    onViewDetails: () -> Unit,
    onViewOnMap: ((Double, Double) -> Unit)?,
    onViewSurveyOnMap: ((String) -> Unit)?
) {
    val date = remember(item.submittedAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(item.submittedAt))
    }

    var expanded by remember { mutableStateOf(false) }

    val hasMapLocation = item.type == SubmissionType.COMPLAINT &&
            item.latitude != null && item.longitude != null &&
            (item.latitude != 0.0 || item.longitude != 0.0)
    val hasSurveyTrack = item.type == SubmissionType.SURVEY && item.hasVideo

    Card(
        modifier  = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null
            ) { expanded = !expanded },
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column {
            // ── Collapsed row ────────────────────────────────────────────────
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Type icon badge
                Surface(
                    color = if (item.type == SubmissionType.COMPLAINT)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        painter            = painterResource(
                            if (item.type == SubmissionType.COMPLAINT) R.drawable.camera
                            else R.drawable.video
                        ),
                        contentDescription = null,
                        modifier           = Modifier.padding(6.dp).size(16.dp),
                        tint               = if (item.type == SubmissionType.COMPLAINT)
                            BrandBlue else MaterialTheme.colorScheme.tertiary
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Title / email / date
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title,
                        fontWeight = FontWeight.SemiBold,
                        style      = MaterialTheme.typography.bodyMedium,
                        maxLines   = if (expanded) Int.MAX_VALUE else 1,
                        overflow   = TextOverflow.Ellipsis
                    )
                    Text(
                        item.submittedBy,
                        style    = MaterialTheme.typography.bodySmall,
                        color    = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                SubmissionStatusChip(item.status, item.type)

                Spacer(Modifier.width(4.dp))

                Icon(
                    imageVector        = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint               = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier           = Modifier.size(18.dp)
                )
            }

            // ── Expanded actions ─────────────────────────────────────────────
            AnimatedVisibility(
                visible = expanded,
                enter   = expandVertically(),
                exit    = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // View Details — always shown, on the left
                        Button(
                            onClick  = { onViewDetails() },
                            modifier = Modifier.weight(1f),
                            shape    = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            colors   = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                        ) {
                            Icon(
                                painter            = painterResource(id = R.drawable.detail),
                                contentDescription = null,
                                modifier           = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("View Details", style = MaterialTheme.typography.labelMedium)
                        }

                        // View on Map — only shown when location data exists
                        if (hasMapLocation || hasSurveyTrack) {
                            Button(
                                onClick  = {
                                    if (hasMapLocation) {
                                        onViewOnMap?.invoke(item.latitude, item.longitude)
                                    } else {
                                        onViewSurveyOnMap?.invoke(item.id)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape    = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.map_flag),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("View on Map", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmissionStatusChip(status: String, type: SubmissionType) {
    val containerColor = when {
        status == "REJECTED" -> MaterialTheme.colorScheme.errorContainer
        type == SubmissionType.COMPLAINT -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val textColor = when {
        status == "REJECTED" -> MaterialTheme.colorScheme.error
        type == SubmissionType.COMPLAINT -> BrandBlue
        else -> MaterialTheme.colorScheme.tertiary
    }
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
