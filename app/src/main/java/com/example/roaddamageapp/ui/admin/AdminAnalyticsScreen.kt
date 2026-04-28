package com.example.roaddamageapp.ui.admin

import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun formatDateMs(ms: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))

internal fun formatPeriodLabel(period: String): String = try {
    when (period.length) {
        7    -> SimpleDateFormat("yyyy-MM",    Locale.getDefault()).parse(period)
                    ?.let { SimpleDateFormat("MMM yy", Locale.getDefault()).format(it) } ?: period
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(period)
                    ?.let { SimpleDateFormat("MMM d",  Locale.getDefault()).format(it) } ?: period
    }
} catch (_: Exception) { period }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAnalyticsScreen(
    onBack: () -> Unit,
    viewModel: AdminAnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    var showFromPicker  by remember { mutableStateOf(false) }
    var showToPicker    by remember { mutableStateOf(false) }
    var selectedPreset  by remember { mutableStateOf("30D") }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Analytics", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadAnalytics() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Date range selector
            DateRangePresetRow(
                selectedPreset = selectedPreset,
                onPresetSelected = { preset ->
                    selectedPreset = preset
                    if (preset != "Custom") {
                        val now  = System.currentTimeMillis()
                        val from = when (preset) {
                            "7D"  -> now - 7  * 86_400_000L
                            "30D" -> now - 30 * 86_400_000L
                            "3M"  -> Calendar.getInstance().apply { add(Calendar.MONTH, -3) }.timeInMillis
                            else  -> Calendar.getInstance().apply { add(Calendar.MONTH, -6) }.timeInMillis
                        }
                        viewModel.setDateRange(from, now)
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

            if (state.loading) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    val composition by rememberLottieComposition(
                        LottieCompositionSpec.Asset("Loading_Animation.json")
                    )
                    LottieAnimation(
                        composition = composition,
                        iterations  = LottieConstants.IterateForever,
                        modifier    = Modifier.size(120.dp)
                    )
                }
            } else if (state.error != null) {
                Text(
                    state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                // Damage breakdown bar chart
                Card(
                    modifier  = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(
                        modifier            = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Damage Type Breakdown by Month",
                            style      = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.damageBreakdown.isNotEmpty()) {
                            val periods     = state.damageBreakdown.map { it.period }.distinct().sorted()
                            val damageTypes = state.damageBreakdown.map { it.damageType }.distinct()
                            val typeColors  = damageTypeChartColors(damageTypes)

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                damageTypes.forEachIndexed { i, type ->
                                    LegendDot(typeColors[i], type.replace("_", " ").take(12))
                                }
                            }

                            SimpleGroupedBarChart(
                                groups     = periods.map { period ->
                                    damageTypes.map { type ->
                                        state.damageBreakdown
                                            .firstOrNull { it.period == period && it.damageType == type }
                                            ?.count?.toFloat() ?: 0f
                                    }
                                },
                                groupLabels = periods.map { formatPeriodLabel(it) },
                                barColors   = typeColors,
                                modifier    = Modifier.fillMaxWidth().height(200.dp)
                            )
                        } else {
                            Box(
                                Modifier.fillMaxWidth().height(80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No damage data for this period",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showFromPicker) {
        AdminDatePickerDialog(
            initialMs = state.fromMs,
            onConfirm = { ms ->
                showFromPicker = false
                viewModel.setDateRange(ms, state.toMs)
            },
            onDismiss = { showFromPicker = false }
        )
    }
    if (showToPicker) {
        AdminDatePickerDialog(
            initialMs = state.toMs,
            onConfirm = { ms ->
                showToPicker = false
                viewModel.setDateRange(state.fromMs, ms)
            },
            onDismiss = { showToPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminDatePickerDialog(
    initialMs: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onConfirm(it) } ?: onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateRangePresetRow(
    selectedPreset: String,
    onPresetSelected: (String) -> Unit
) {
    val presets = listOf("7D" to "7 Days", "30D" to "30 Days", "3M" to "3 Months", "6M" to "6 Months", "Custom" to "Custom")
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding        = PaddingValues(horizontal = 0.dp)
    ) {
        items(presets) { (key, label) ->
            FilterChip(
                selected = selectedPreset == key,
                onClick  = { onPresetSelected(key) },
                label    = { Text(label) }
            )
        }
    }
}

@Composable
private fun SimpleLineChart(
    series: List<Pair<Color, List<Float>>>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val allValues = series.flatMap { it.second }
    val maxVal = allValues.maxOrNull()?.takeIf { it > 0f } ?: 1f

    Canvas(modifier = modifier.padding(bottom = 20.dp, start = 8.dp, end = 8.dp, top = 8.dp)) {
        val w = size.width
        val h = size.height
        val n = (series.firstOrNull()?.second?.size ?: 0).coerceAtLeast(2)
        val stepX = w / (n - 1).toFloat()

        // Grid lines
        val gridPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.LTGRAY
            strokeWidth = 1f
            alpha = 80
        }
        repeat(4) { i ->
            val y = h * (1f - (i + 1) / 4f)
            drawContext.canvas.nativeCanvas.drawLine(0f, y, w, y, gridPaint)
        }

        // Series lines
        series.forEach { (color, values) ->
            if (values.size < 2) return@forEach
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = h * (1f - v / maxVal)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 3f))

            // Dots
            values.forEachIndexed { i, v ->
                drawCircle(color, radius = 5f, center = Offset(i * stepX, h * (1f - v / maxVal)))
            }
        }

        // X-axis labels
        val labelPaint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.GRAY
            textSize  = 28f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        labels.forEachIndexed { i, label ->
            drawContext.canvas.nativeCanvas.drawText(
                label, i * stepX, h + 36f, labelPaint
            )
        }
    }
}

@Composable
private fun SimpleGroupedBarChart(
    groups: List<List<Float>>,
    groupLabels: List<String>,
    barColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val maxVal = groups.flatten().maxOrNull()?.takeIf { it > 0f } ?: 1f
    val barsPerGroup = barColors.size

    Canvas(modifier = modifier.padding(bottom = 20.dp, start = 8.dp, end = 8.dp, top = 8.dp)) {
        val w = size.width
        val h = size.height
        val n = groups.size.coerceAtLeast(1)
        val groupWidth = w / n
        val barWidth   = (groupWidth * 0.8f) / barsPerGroup
        val groupGap   = groupWidth * 0.1f

        val labelPaint = android.graphics.Paint().apply {
            color     = android.graphics.Color.GRAY
            textSize  = 28f
            textAlign = android.graphics.Paint.Align.CENTER
        }

        groups.forEachIndexed { gi, bars ->
            val groupLeft = gi * groupWidth + groupGap
            bars.forEachIndexed { bi, value ->
                val barLeft = groupLeft + bi * barWidth
                val barHeight = h * (value / maxVal)
                drawRect(
                    color    = barColors.getOrElse(bi) { Color.Gray },
                    topLeft  = Offset(barLeft, h - barHeight),
                    size     = Size(barWidth * 0.9f, barHeight)
                )
            }
            drawContext.canvas.nativeCanvas.drawText(
                groupLabels.getOrElse(gi) { "" },
                gi * groupWidth + groupWidth / 2f,
                h + 36f,
                labelPaint
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp)
    }
}

private fun damageTypeChartColors(types: List<String>): List<Color> {
    val palette = listOf(
        Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFFF97316),
        Color(0xFFEAB308), Color(0xFF94A3B8), Color(0xFF6366F1)
    )
    return types.mapIndexed { i, _ -> palette[i % palette.size] }
}
