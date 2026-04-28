package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar

private val DAMAGE_TYPES = listOf(
    null to "All Types",
    "POTHOLE" to "Pothole",
    "ALLIGATOR_CRACK" to "Alligator Crack",
    "LONGITUDINAL_CRACK" to "Longitudinal Crack",
    "TRANSVERSE_CRACK" to "Transverse Crack",
    "OTHER" to "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportScreen(
    onBack: () -> Unit,
    viewModel: AdminReportViewModel = hiltViewModel()
) {
    val state       by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }

    var showFromPicker      by remember { mutableStateOf(false) }
    var showToPicker        by remember { mutableStateOf(false) }
    var damageTypeExpanded  by remember { mutableStateOf(false) }
    var selectedPreset      by remember { mutableStateOf("MONTH") }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let {
            snackbarHost.showSnackbar(it)
            viewModel.clearSuccessMessage()
        }
    }
    LaunchedEffect(state.exportMessage) {
        state.exportMessage?.let {
            snackbarHost.showSnackbar(it)
            viewModel.clearExportMessage()
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let { snackbarHost.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("AI Report", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Date range
            DateRangePresetRow(
                selectedPreset   = selectedPreset,
                onPresetSelected = { preset ->
                    selectedPreset = preset
                    if (preset != "Custom") {
                        val (from, to) = presetToDateRange(preset)
                        viewModel.setDateRange(from, to)
                    } else {
                        showFromPicker = true
                    }
                }
            )
            if (selectedPreset == "Custom") {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick        = { showFromPicker = true },
                        modifier       = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("From: ${formatDateMs(state.fromMs)}", fontSize = 12.sp, maxLines = 2)
                    }
                    OutlinedButton(
                        onClick        = { showToPicker = true },
                        modifier       = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("To: ${formatDateMs(state.toMs)}", fontSize = 12.sp, maxLines = 2)
                    }
                }
            }

            // Damage type filter
            ExposedDropdownMenuBox(
                expanded         = damageTypeExpanded,
                onExpandedChange = { damageTypeExpanded = it },
                modifier         = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value            = DAMAGE_TYPES.firstOrNull { it.first == state.damageTypeFilter }?.second ?: "All Types",
                    onValueChange    = {},
                    readOnly         = true,
                    label            = { Text("Damage Type") },
                    trailingIcon     = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = damageTypeExpanded) },
                    modifier         = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded         = damageTypeExpanded,
                    onDismissRequest = { damageTypeExpanded = false }
                ) {
                    DAMAGE_TYPES.forEach { (value, label) ->
                        DropdownMenuItem(
                            text    = { Text(label) },
                            onClick = {
                                viewModel.setDamageTypeFilter(value)
                                damageTypeExpanded = false
                            }
                        )
                    }
                }
            }

            // Include AI toggle
            Row(
                modifier             = Modifier.fillMaxWidth(),
                verticalAlignment    = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Include AI Narrative", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Uses LLM to Generate Insights", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked         = state.includeAi,
                    onCheckedChange = { viewModel.setIncludeAi(it) }
                )
            }

            Column(
                modifier            = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Generate button
                Button(
                    onClick  = { viewModel.generateReport() },
                    enabled  = !state.loading && !state.exportLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape    = RoundedCornerShape(8.dp)
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color       = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generating…")
                    } else {
                        Text("Generate Insights", fontSize = 15.sp)
                    }
                }

                // Export button — only shown after a successful generate
                if (state.reportReady) {
                    Button(
                        onClick  = { viewModel.exportReport("pdf") },
                        enabled  = !state.loading && !state.exportLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape    = RoundedCornerShape(8.dp)
                    ) {
                        if (state.exportLoading) {
                            CircularProgressIndicator(
                                modifier    = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color       = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Exporting…")
                        } else {
                            Text("Export PDF", fontSize = 15.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showFromPicker) {
        AdminDatePickerDialog(
            initialMs = state.fromMs,
            onConfirm = { ms ->
                showFromPicker = false
                val newTo = if (state.toMs < ms) ms else state.toMs
                viewModel.setDateRange(ms, newTo)
            },
            onDismiss = { showFromPicker = false }
        )
    }
    if (showToPicker) {
        AdminDatePickerDialog(
            initialMs = state.toMs,
            onConfirm = { ms ->
                showToPicker = false
                val clampedMs = if (ms < state.fromMs) state.fromMs else ms
                viewModel.setDateRange(state.fromMs, clampedMs)
            },
            onDismiss = { showToPicker = false }
        )
    }
}
