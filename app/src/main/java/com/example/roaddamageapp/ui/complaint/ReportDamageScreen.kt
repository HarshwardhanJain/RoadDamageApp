package com.example.roaddamageapp.ui.complaint

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import com.example.roaddamageapp.R
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.ui.course.CourseViewModel
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.util.FileHelper

private val DAMAGE_TYPES = listOf("Longitudinal Crack", "Lateral Crack", "Alligator Crack", "Pothole")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDamageScreen(
    onBack: () -> Unit,
    onSubmitSuccess: () -> Unit = onBack,
    viewModel: ComplaintViewModel = hiltViewModel(),
    courseViewModel: CourseViewModel = hiltViewModel()
) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState        by viewModel.uiState.collectAsStateWithLifecycle()
    val complaints     by viewModel.complaints.collectAsStateWithLifecycle()
    val courses        by courseViewModel.courses.collectAsStateWithLifecycle()

    val isDuplicateTitle = remember(uiState.title, complaints, courses) {
        val trimmed = uiState.title.trim()
        trimmed.isNotBlank() && (
            complaints.any { it.title.trim().equals(trimmed, ignoreCase = true) } ||
            courses.any    { it.name.trim().equals(trimmed, ignoreCase = true) }
        )
    }

    // Auto-restart GPS acquisition when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.fetchLocation()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // GPS prompt triggered by ViewModel after 3-second timeout
    if (uiState.showGpsPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissGpsPrompt() },
            title   = { Text("GPS Required") },
            text    = { Text("Please enable GPS to submit a complaint with an accurate location.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissGpsPrompt()
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) { Text("Open Settings") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissGpsPrompt() }) { Text("Cancel") }
            }
        )
    }

    // Photo capture
    var capturedFile by remember { mutableStateOf<java.io.File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) viewModel.setPhotoPath(capturedFile?.absolutePath)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = FileHelper.newComplaintPhotoFile(context)
            capturedFile = file
            val uri  = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            cameraLauncher.launch(uri)
        }
    }

    fun launchCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            val file = FileHelper.newComplaintPhotoFile(context)
            capturedFile = file
            val uri  = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            cameraLauncher.launch(uri)
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Navigate to submissions after successful submit
    LaunchedEffect(uiState.submitted) {
        if (uiState.submitted) {
            viewModel.onNavigated()
            onSubmitSuccess()
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Report Road Damage") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Cancel") } }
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
            // Location
            LocationCard(uiState, onRefresh = { viewModel.fetchLocation() })

            // Damage type
            Text("Damage Type", style = MaterialTheme.typography.labelLarge)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement   = Arrangement.spacedBy(4.dp)
            ) {
                DAMAGE_TYPES.forEach { type ->
                    FilterChip(
                        selected = uiState.damageType == type,
                        onClick  = { viewModel.setDamageType(type) },
                        label    = { Text(type) }
                    )
                }
            }

            // Title
            OutlinedTextField(
                value         = uiState.title,
                onValueChange = viewModel::setTitle,
                label         = { Text("Title *") },
                singleLine    = true,
                isError       = uiState.error != null || isDuplicateTitle,
                modifier      = Modifier.fillMaxWidth()
            )
            if (isDuplicateTitle) { DuplicateTitleWarning() }

            // Description
            OutlinedTextField(
                value         = uiState.description,
                onValueChange = viewModel::setDescription,
                label         = { Text("Description (Optional)") },
                minLines      = 3,
                modifier      = Modifier.fillMaxWidth()
            )

            // Photo preview
            val photoFile = uiState.photoPath?.let { java.io.File(it) }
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
                )
            }
            OutlinedButton(
                onClick  = ::launchCamera,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (uiState.photoPath != null) "Change Photo" else "Add Photo *")
            }

            // Error
            if (uiState.error != null) {
                Text(uiState.error!!, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick  = { viewModel.submit() },
                enabled  = !uiState.saving && uiState.latitude != null && uiState.photoPath != null && !isDuplicateTitle,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.saving) CircularProgressIndicator(
                    modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                    color    = MaterialTheme.colorScheme.onPrimary
                )
                else Text("Submit Report")
            }
        }
    }
}

@Composable
internal fun DuplicateTitleWarning() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(BrandBlue)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(painter = painterResource(id = R.drawable.warning), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("This title is already in use. Please choose another.", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LocationCard(state: ComplaintViewModel.UiState, onRefresh: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.locationLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Acquiring GPS…", style = MaterialTheme.typography.bodySmall)
            } else if (state.latitude != null) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Location acquired", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "%.5f, %.5f".format(state.latitude, state.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                }
            } else {
                Text("Location unavailable", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRefresh) { Text("Retry") }
            }
        }
    }
}
