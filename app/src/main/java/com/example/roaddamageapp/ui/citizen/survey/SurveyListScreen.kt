package com.example.roaddamageapp.ui.citizen.survey

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.data.local.entity.SurveyEntity
import com.example.roaddamageapp.ui.theme.BrandBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyListScreen(
    onStartRecording: (courseId: Long) -> Unit,
    onCreateCourse: () -> Unit,
    onBack: () -> Unit,
    viewModel: SurveyViewModel = hiltViewModel()
) {
    val courses        by viewModel.courses.collectAsStateWithLifecycle()
    val uploadStatuses by viewModel.courseUploadStatuses.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Survey Courses") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateCourse) {
                Icon(Icons.Default.Add, contentDescription = "New course")
            }
        }
    ) { padding ->
        if (courses.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No courses yet", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tap + to create your first survey course",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(courses, key = { it.id }) { course ->
                    SurveyCard(
                        course        = course,
                        uploadStatus  = uploadStatuses[course.id],
                        onClick       = { onStartRecording(course.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SurveyCard(course: SurveyEntity, uploadStatus: String?, onClick: () -> Unit) {
    val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(course.createdAt))

    // Map empty reviewStatus to "OPEN" for display
    val reviewLabel = if (course.reviewStatus.isEmpty()) "OPEN" else course.reviewStatus

    Card(
        modifier  = Modifier.fillMaxWidth().clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    course.name,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                // Both chips side by side
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (uploadStatus != null) SurveyChip(if (uploadStatus == "UPLOADED") "Uploaded" else "Uploading…")
                    SurveyChip(surveyStatusLabel(reviewLabel), isRejected = course.reviewStatus == "REJECTED")
                }
            }
            if (course.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    course.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(dateStr, style = MaterialTheme.typography.labelSmall, color = Color.Black)
        }
    }
}

private fun surveyStatusLabel(status: String) = when (status) {
    "OPEN"      -> "Open"
    "IN_REVIEW" -> "In Review"
    "APPROVED"  -> "AI: Approved"
    "REJECTED"  -> "AI: Rejected"
    else        -> status.replace("_", " ")
}

@Composable
private fun SurveyChip(label: String, isRejected: Boolean = false) {
    val containerColor = if (isRejected) MaterialTheme.colorScheme.errorContainer
                         else MaterialTheme.colorScheme.primaryContainer
    val textColor      = if (isRejected) MaterialTheme.colorScheme.error
                         else BrandBlue
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
