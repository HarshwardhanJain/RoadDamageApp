package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.BrandBlueLight
import com.example.roaddamageapp.ui.theme.StatusError
import com.example.roaddamageapp.ui.theme.StatusSuccess
import com.example.roaddamageapp.ui.theme.StatusWarning

private val AmberContainer    = Color(0xFFFEF3C7)
private val GreenContainer    = Color(0xFFDCFCE7)
private val TealSecondary     = Color(0xFF4A7A6E)
private val TealContainer     = Color(0xFFCCEAE4)
private val RedContainer      = Color(0xFFFFE4E6)

private val damageTypeColors = mapOf(
    "POTHOLE"            to Color(0xFFEF4444),  // red
    "ALLIGATOR_CRACK"    to Color(0xFFF59E0B),  // amber
    "ALLIGATOR_CRACKING" to Color(0xFFF59E0B),  // amber (alias)
    "LONGITUDINAL_CRACK" to Color(0xFFF97316),  // orange
    "LONGITUDINAL"       to Color(0xFFF97316),  // orange (alias)
    "TRANSVERSE_CRACK"   to Color(0xFFEAB308),  // yellow
    "TRANSVERSE"         to Color(0xFFEAB308),  // yellow (alias)
    "OTHER"              to Color(0xFF94A3B8),  // muted slate
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminName: String,
    onNavigateToSubmissions: ((typeFilter: String?, statusFilter: String?) -> Unit)? = null,
    onNavigateToAnalytics: (() -> Unit)? = null,
    onNavigateToReports: (() -> Unit)? = null,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val usersState       by viewModel.usersState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadSubmissions()
        viewModel.loadUsers()
    }

    val allItems        = submissionsState.items
    val complaints      = allItems.filter { it.type == SubmissionType.COMPLAINT }
    val surveys         = allItems.filter { it.type == SubmissionType.SURVEY }
    val complaintsCount = complaints.size
    val surveysCount    = surveys.size
    val totalCount      = complaintsCount + surveysCount
    val usersCount      = usersState.users.size

    val now           = System.currentTimeMillis()
    val approvedCount = allItems.count { it.status == "APPROVED" }
    val rejectedCount = allItems.count { it.status == "REJECTED" }

    val overdueCount = complaints.count {
        it.status in listOf("OPEN", "IN_REVIEW") && (now - it.submittedAt) > 7 * 86_400_000L
    }

    var damageTab by remember { mutableStateOf("ALL") }

    val filteredForDamage = when (damageTab) {
        "APPROVED" -> allItems.filter { it.status == "APPROVED" }
        "REJECTED" -> allItems.filter { it.status == "REJECTED" }
        else       -> allItems
    }
    val fromComplaints = filteredForDamage
        .filter { it.type == SubmissionType.COMPLAINT && it.detection?.detected == true }
        .flatMap { item ->
            val breakdown = item.detection?.damageBreakdown
            if (!breakdown.isNullOrEmpty()) {
                breakdown.map { d -> d.damageType to d.count }
            } else {
                listOfNotNull(item.detection?.bestDamageType?.let { t -> t to 1 })
            }
        }
        .groupBy { it.first }
        .map { (type, pairs) -> type to pairs.sumOf { it.second } }
        .sortedByDescending { it.second }
    val fromSurveys = filteredForDamage
        .filter { it.type == SubmissionType.SURVEY }
        .flatMap { it.detection?.damageBreakdown?.map { d -> d.damageType to d.count } ?: emptyList() }
        .groupBy { it.first }
        .map { (type, pairs) -> type to pairs.sumOf { it.second } }
        .sortedByDescending { it.second }
    val overallMax = ((fromComplaints + fromSurveys).maxOfOrNull { it.second } ?: 1).toFloat()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = {
                Text("Dashboard", fontWeight = FontWeight.SemiBold, color = Color.Black)
            })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Text(
                "Welcome back, $adminName",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color      = Color.Black
            )

            // KPI cards — row 1
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Total Submissions",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = totalCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.submissions_admin),
                    iconColor = TealSecondary,
                    bgColor   = TealContainer,
                    loading   = submissionsState.loading,
                    onClick   = { onNavigateToSubmissions?.invoke(null, null) },
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Total Users",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = usersCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.user_management),
                    iconColor = TealSecondary,
                    bgColor   = TealContainer,
                    loading   = usersState.loading,
                    modifier  = Modifier.weight(1f)
                )
            }

            // KPI cards — row 2
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Complaints",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = complaintsCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.complaints_admin),
                    iconColor = StatusWarning,
                    bgColor   = AmberContainer,
                    loading   = submissionsState.loading,
                    onClick   = { onNavigateToSubmissions?.invoke("COMPLAINT", null) },
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Surveys",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = surveysCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.survey_admin),
                    iconColor = BrandBlue,
                    bgColor   = BrandBlueLight,
                    loading   = submissionsState.loading,
                    onClick   = { onNavigateToSubmissions?.invoke("SURVEY", null) },
                    modifier  = Modifier.weight(1f)
                )
            }

            // KPI cards — row 3
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Approved",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = approvedCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.approved),
                    iconColor = StatusSuccess,
                    bgColor   = GreenContainer,
                    loading   = submissionsState.loading,
                    onClick   = { onNavigateToSubmissions?.invoke(null, "APPROVED") },
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "Rejected",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = rejectedCount.toString(),
                    valueStyle = MaterialTheme.typography.titleLarge,
                    icon      = painterResource(R.drawable.rejected),
                    iconColor = StatusError,
                    bgColor   = RedContainer,
                    loading   = submissionsState.loading,
                    onClick   = { onNavigateToSubmissions?.invoke(null, "REJECTED") },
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
                            color = Color.Black
                        )
                    }
                }
            }

            // Damage type breakdown card
            if (!submissionsState.loading) {
                Card(
                    modifier  = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(0.dp),
                    colors    = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(
                        modifier            = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Damage Type Breakdown",
                            style      = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.Black
                        )

                        // Filter tabs
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL", "APPROVED", "REJECTED").forEach { tab ->
                                FilterChip(
                                    selected = damageTab == tab,
                                    onClick  = { damageTab = tab },
                                    label    = { Text(tab.replace("_", " "), fontSize = 12.sp) },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }

                        // Complaints section
                        Row(
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter            = painterResource(R.drawable.camera),
                                contentDescription = null,
                                modifier           = Modifier.size(14.dp),
                                tint               = Color.Black
                            )
                            Text(
                                "Complaints (AI detected)",
                                style      = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color      = Color.Black
                            )
                        }
                        if (fromComplaints.isEmpty()) {
                            Text(
                                "No complaint data for this filter",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.Black
                            )
                        } else {
                            fromComplaints.forEach { (type, count) ->
                                DamageTypeRow(type = type, count = count, maxCount = overallMax)
                            }
                        }

                        HorizontalDivider()

                        // Surveys section
                        Row(
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter            = painterResource(R.drawable.video),
                                contentDescription = null,
                                modifier           = Modifier.size(14.dp),
                                tint               = Color.Black
                            )
                            Text(
                                "Surveys (AI detected)",
                                style      = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color      = Color.Black
                            )
                        }
                        if (fromSurveys.isEmpty()) {
                            Text(
                                "No survey detection data for this filter",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.Black
                            )
                        } else {
                            fromSurveys.forEach { (type, count) ->
                                DamageTypeRow(type = type, count = count, maxCount = overallMax)
                            }
                        }
                    }
                }
            }

            // Quick Actions
            Text(
                "Quick Actions",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color      = Color.Black
            )
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    label     = "Analytics",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = "Trend",
                    valueStyle = MaterialTheme.typography.bodyLarge,
                    icon      = painterResource(R.drawable.trend_analytics),
                    iconColor = TealSecondary,
                    bgColor   = TealContainer,
                    loading   = false,
                    onClick   = { onNavigateToAnalytics?.invoke() },
                    modifier  = Modifier.weight(1f)
                )
                StatCard(
                    label     = "AI Report",
                    labelStyle = MaterialTheme.typography.bodyMedium,
                    value     = "Export",
                    valueStyle = MaterialTheme.typography.bodyLarge,
                    icon      = painterResource(R.drawable.export_ai_report),
                    iconColor = TealSecondary,
                    bgColor   = TealContainer,
                    loading   = false,
                    onClick   = { onNavigateToReports?.invoke() },
                    modifier  = Modifier.weight(1f)
                )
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

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DamageTypeRow(type: String, count: Int, maxCount: Float) {
    val normalizedType = type.uppercase().replace(" ", "_").replace("-", "_")
    val dotColor = damageTypeColors[normalizedType]
        ?: damageTypeColors.entries.firstOrNull { normalizedType.contains(it.key) || it.key.contains(normalizedType) }?.value
        ?: BrandBlue
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(10.dp).background(dotColor, CircleShape))
        Text(
            type.replace("_", " ")
                .split(" ")
                .joinToString(" ") { it.lowercase().replaceFirstChar { c -> c.uppercase() } },
            style    = MaterialTheme.typography.bodyMedium,
            color    = Color.Black,
            modifier = Modifier.width(110.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress   = { count.toFloat() / maxCount },
            modifier   = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
            color      = dotColor,
            trackColor = dotColor.copy(alpha = 0.15f)
        )
        Text(
            count.toString(),
            style      = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color      = Color.Black,
            modifier   = Modifier.width(24.dp),
            textAlign  = TextAlign.End
        )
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
    onClick: (() -> Unit)? = null,
    valueStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineSmall,
    labelStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelMedium,
    modifier: Modifier = Modifier
) {
    Card(
        modifier  = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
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
                    style      = valueStyle,
                    fontWeight = FontWeight.Bold,
                    color      = Color.Black
                )
            }
            Text(
                label,
                style = labelStyle,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    }
}
