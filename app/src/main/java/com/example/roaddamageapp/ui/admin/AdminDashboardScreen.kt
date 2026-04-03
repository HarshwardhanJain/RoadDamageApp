package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.BrandBlueLight
import com.example.roaddamageapp.ui.theme.StatusError
import com.example.roaddamageapp.ui.theme.StatusSuccess
import com.example.roaddamageapp.ui.theme.StatusWarning

private val AmberContainer = Color(0xFFFEF3C7)
private val GreenContainer = Color(0xFFDCFCE7)
private val TealSecondary  = Color(0xFF4A7A6E)
private val TealContainer  = Color(0xFFCCEAE4)
private val RedContainer   = Color(0xFFFFE4E6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminName: String,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val usersState       by viewModel.usersState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadSubmissions()
        viewModel.loadUsers()
    }

    val complaints      = submissionsState.items.filter { it.type == SubmissionType.COMPLAINT }
    val surveys         = submissionsState.items.filter { it.type == SubmissionType.SURVEY }
    val complaintsCount = complaints.size
    val surveysCount    = surveys.size
    val totalCount      = complaintsCount + surveysCount
    val usersCount      = usersState.users.size

    val now          = System.currentTimeMillis()
    val approvedCount = submissionsState.items.count { it.status == "APPROVED" }
    val rejectedCount = submissionsState.items.count { it.status == "REJECTED" }

    val overdueCount = complaints.count {
        it.status in listOf("OPEN", "IN_REVIEW") && (now - it.submittedAt) > 7 * 86_400_000L
    }

    val damageTypeBreakdown = complaints
        .groupBy { it.damageType ?: "OTHER" }
        .map { (type, list) -> type to list.size }
        .sortedByDescending { it.second }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = { Text("Dashboard", fontWeight = FontWeight.SemiBold) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Greeting
            Text(
                "Welcome back, $adminName",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // Stat cards 2×2
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Total Submissions",
                    value     = totalCount.toString(),
                    icon      = painterResource(R.drawable.submissions_admin),
                    iconColor = BrandBlue,
                    bgColor   = BrandBlueLight,
                    loading   = submissionsState.loading,
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Complaints",
                    value     = complaintsCount.toString(),
                    icon      = painterResource(R.drawable.complaints_admin),
                    iconColor = StatusWarning,
                    bgColor   = AmberContainer,
                    loading   = submissionsState.loading,
                    modifier  = Modifier.weight(1f)
                )
            }
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Surveys",
                    value     = surveysCount.toString(),
                    icon      = painterResource(R.drawable.survey_admin),
                    iconColor = StatusSuccess,
                    bgColor   = GreenContainer,
                    loading   = submissionsState.loading,
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Total Users",
                    value     = usersCount.toString(),
                    icon      = painterResource(R.drawable.user_management),
                    iconColor = TealSecondary,
                    bgColor   = TealContainer,
                    loading   = usersState.loading,
                    modifier  = Modifier.weight(1f)
                )
            }
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Approved",
                    value     = approvedCount.toString(),
                    icon      = painterResource(R.drawable.approved),
                    iconColor = StatusSuccess,
                    bgColor   = GreenContainer,
                    loading   = submissionsState.loading,
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Rejected",
                    value     = rejectedCount.toString(),
                    icon      = painterResource(R.drawable.rejected),
                    iconColor = StatusError,
                    bgColor   = RedContainer,
                    loading   = submissionsState.loading,
                    modifier  = Modifier.weight(1f)
                )
            }

            // Backlog alert
            if (overdueCount > 0) {
                Card(
                    modifier  = Modifier.fillMaxWidth(),
                    colors    = CardDefaults.cardColors(containerColor = AmberContainer),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Row(
                        modifier              = Modifier.padding(12.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter            = painterResource(R.drawable.warning),
                            contentDescription = null,
                            tint               = StatusWarning,
                            modifier           = Modifier.size(20.dp)
                        )
                        Text(
                            "$overdueCount complaint${if (overdueCount > 1) "s" else ""} open for more than 7 days",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF92400E)
                        )
                    }
                }
            }

            // Damage type breakdown
            if (damageTypeBreakdown.isNotEmpty() && !submissionsState.loading) {
                Text(
                    "Damage Types",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(damageTypeBreakdown) { (type, count) ->
                        SuggestionChip(
                            onClick = {},
                            label   = { Text("$type  $count") }
                        )
                    }
                }
            }

            // Error
            val err = submissionsState.error ?: usersState.error
            if (err != null) {
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: Painter,
    iconColor: Color,
    bgColor: Color,
    loading: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier  = modifier,
        elevation = CardDefaults.cardElevation(2.dp),
        colors    = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Column(
            modifier            = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter            = icon,
                contentDescription = null,
                tint               = iconColor,
                modifier           = Modifier.size(20.dp)
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color       = iconColor
                )
            } else {
                Text(
                    value,
                    style      = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
