package com.example.roaddamageapp.ui.course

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
import com.example.roaddamageapp.data.local.entity.CourseEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseListScreen(
    onStartRecording: (courseId: Long) -> Unit,
    onCreateCourse: () -> Unit,
    onBack: () -> Unit,
    viewModel: CourseViewModel = hiltViewModel()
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
                    CourseCard(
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
private fun CourseCard(course: CourseEntity, uploadStatus: String?, onClick: () -> Unit) {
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
                    if (uploadStatus != null) UploadStatusChip(uploadStatus)
                    ReviewStatusChip(reviewLabel)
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

@Composable
private fun UploadStatusChip(status: String) {
    val (containerColor, textColor) = when (status) {
        "UPLOADED"  -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else        -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer // UPLOADING
    }
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            status,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ReviewStatusChip(status: String) {
    val (containerColor, textColor) = when (status) {
        "OPEN"      -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        "IN_REVIEW" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        "APPROVED"  -> Color(0xFFDCF5E7) to Color(0xFF1B7340)
        "REJECTED"  -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else        -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = containerColor, shape = MaterialTheme.shapes.small) {
        Text(
            status.replace("_", " "),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
