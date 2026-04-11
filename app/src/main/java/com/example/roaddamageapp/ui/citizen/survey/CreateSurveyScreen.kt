package com.example.roaddamageapp.ui.citizen.survey

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.citizen.complaint.ComplaintViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSurveyScreen(
    onCourseCreated: (courseId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: SurveyViewModel = hiltViewModel(),
    complaintViewModel: ComplaintViewModel = hiltViewModel()
) {
    val state      by viewModel.createState.collectAsStateWithLifecycle()
    val courses    by viewModel.courses.collectAsStateWithLifecycle()
    val complaints by complaintViewModel.complaints.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    val isDuplicateTitle = remember(name, complaints, courses, state.saving, state.savedCourseId) {
        if (state.saving || state.savedCourseId != null) return@remember false
        val trimmed = name.trim()
        trimmed.isNotBlank() && (
            courses.any    { it.name.trim().equals(trimmed, ignoreCase = true) } ||
            complaints.any { it.title.trim().equals(trimmed, ignoreCase = true) }
        )
    }

    // Navigate away once course is saved
    LaunchedEffect(state.savedCourseId) {
        val id = state.savedCourseId
        if (id != null) {
            viewModel.onNavigated()
            onCourseCreated(id)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("New Survey") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Cancel") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value          = name,
                onValueChange  = { name = it; viewModel.clearError() },
                label          = { Text("Survey Name *") },
                placeholder    = { Text("e.g. NH-44 Morning Run") },
                singleLine     = true,
                isError        = state.error != null || isDuplicateTitle,
                supportingText = if (isDuplicateTitle) {
                    { Text("Title already in use") }
                } else null,
                modifier       = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                placeholder = { Text("Road section, area, or notes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = { viewModel.createCourse(name, description) },
                enabled = !state.saving && name.isNotBlank() && !isDuplicateTitle,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Create & Start Survey")
                }
            }
        }
    }
}
