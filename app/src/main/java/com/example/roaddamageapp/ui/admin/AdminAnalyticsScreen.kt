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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.style.TextAlign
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

internal fun presetToDateRange(preset: String): Pair<Long, Long> {
    val now = System.currentTimeMillis()
    val cal = Calendar.getInstance()
    val from = when (preset) {
        "DAY"   -> { cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0); cal.timeInMillis }
        "WEEK"  -> { cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0); cal.timeInMillis }
        "MONTH" -> { cal.set(Calendar.DAY_OF_MONTH, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0); cal.timeInMillis }
        "YEAR"  -> { cal.set(Calendar.DAY_OF_YEAR, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0); cal.timeInMillis }
        else    -> now - 30 * 86_400_000L
    }
    return from to now
}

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
    var selectedPreset  by remember { mutableStateOf("MONTH") }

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
                    IconButton(onClick = { viewModel.loadAnalytics(force = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.loading) {
                val composition by rememberLottieComposition(
                    LottieCompositionSpec.Asset("Loading_Animation.json")
                )
                LottieAnimation(
                    composition = composition,
                    iterations  = LottieConstants.IterateForever,
                    modifier    = Modifier.size(120.dp).align(Alignment.Center)
                )
            } else Column(
                modifier = Modifier
                    .fillMaxSize()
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

            if (state.error != null) {
                Text(
                    state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                // ── Chart 1: Damage Volume Over Time — simple bar ────────────
                TrendCard(title = "Damage Volume Over Time") {
                    val periods = state.damageBreakdown.map { it.period }.distinct().sorted()
                    val volumes = periods.map { p -> state.damageBreakdown.filter { it.period == p }.sumOf { it.count }.toFloat() }
                    if (periods.isNotEmpty()) {
                        Column(
                            modifier            = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimpleBarChart(
                                values   = volumes,
                                labels   = periods.map { formatPeriodLabel(it) },
                                barColor = Color(0xFF4A7A6E),
                                modifier = Modifier.fillMaxWidth().height(200.dp)
                            )
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                LegendDot(Color(0xFF4A7A6E), "Total Damage")
                            }
                        }
                    } else { NoDataBox() }
                }

                // ── Chart 2: Damage Type Trend — stacked bar ──────────────────
                TrendCard(title = "Damage Type Trend") {
                    val allDamageTypes = listOf("POTHOLE", "ALLIGATOR_CRACK", "LONGITUDINAL_CRACK", "TRANSVERSE_CRACK", "OTHER")
                    val allTypeColors  = damageTypeChartColors(allDamageTypes)
                    if (state.damageBreakdown.isNotEmpty()) {
                        val periods = state.damageBreakdown.map { it.period }.distinct().sorted()
                        Column(
                            modifier            = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimpleStackedBarChart(
                                groups      = periods.map { p ->
                                    allDamageTypes.map { type ->
                                        state.damageBreakdown.firstOrNull { it.period == p && it.damageType == type }?.count?.toFloat() ?: 0f
                                    }
                                },
                                groupLabels = periods.map { formatPeriodLabel(it) },
                                barColors   = allTypeColors,
                                modifier    = Modifier.fillMaxWidth().height(200.dp)
                            )
                            // Row 1: Pothole, Alligator Crack
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment     = Alignment.CenterVertically
                            ) {
                                allDamageTypes.take(2).forEachIndexed { i, type ->
                                    if (i > 0) Spacer(Modifier.width(12.dp))
                                    LegendDot(allTypeColors[i], type.replace("_", " ").split(" ").joinToString(" ") { it.lowercase().replaceFirstChar { c -> c.uppercase() } })
                                }
                            }
                            // Row 2: Longitudinal Crack, Transverse Crack, Other
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment     = Alignment.CenterVertically
                            ) {
                                allDamageTypes.drop(2).forEachIndexed { i, type ->
                                    if (i > 0) Spacer(Modifier.width(12.dp))
                                    LegendDot(allTypeColors[i + 2], type.replace("_", " ").split(" ").joinToString(" ") { it.lowercase().replaceFirstChar { c -> c.uppercase() } })
                                }
                            }
                        }
                    } else { NoDataBox() }
                }

                // ── Chart 3: Severity Distribution — donut ────────────────────
                TrendCard(title = "Severity Distribution") {
                    val severities = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW")
                    val sevColors  = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFF59E0B), Color(0xFF4CAF50))
                    val sevTotals  = severities.map { sev -> state.severityTrend.filter { it.severity == sev }.sumOf { it.count }.toFloat() }
                    if (sevTotals.any { it > 0f }) {
                        Column(
                            modifier            = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SimpleDonutChart(
                                values   = sevTotals,
                                colors   = sevColors,
                                modifier = Modifier.size(180.dp)
                            )
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment     = Alignment.CenterVertically
                            ) {
                                severities.forEachIndexed { i, sev ->
                                    if (i > 0) Spacer(Modifier.width(16.dp))
                                    LegendDot(sevColors[i], "${sev.lowercase().replaceFirstChar { it.uppercase() }}  ${sevTotals[i].toInt()}")
                                }
                            }
                        }
                    } else { NoDataBox() }
                }
            }

            Spacer(Modifier.height(16.dp))
            } // end Column
        } // end Box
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

@Composable
private fun TrendCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(
            modifier            = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            content()
        }
    }
}

@Composable
private fun NoDataBox() {
    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
        Text("No data for this period", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateRangePresetRow(
    selectedPreset: String,
    onPresetSelected: (String) -> Unit
) {
    val presets = listOf("DAY" to "Day", "WEEK" to "Week", "MONTH" to "Month", "YEAR" to "Year", "Custom" to "Custom")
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
        val n = (series.firstOrNull()?.second?.size ?: 0).coerceAtLeast(1)
        val stepX = if (n > 1) w / (n - 1).toFloat() else w / 2f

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

        // Series lines + dots
        series.forEach { (color, values) ->
            if (values.isEmpty()) return@forEach
            if (values.size >= 2) {
                val path = Path()
                values.forEachIndexed { i, v ->
                    val x = if (n > 1) i * stepX else w / 2f
                    val y = h * (1f - v / maxVal)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(width = 3f))
            }
            // Dots — drawn for all cases including single point
            values.forEachIndexed { i, v ->
                val x = if (n > 1) i * stepX else w / 2f
                drawCircle(color, radius = 7f, center = Offset(x, h * (1f - v / maxVal)))
            }
        }

        // X-axis labels
        val labelPaint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.GRAY
            textSize  = 28f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        labels.forEachIndexed { i, label ->
            val x = if (n > 1) i * stepX else w / 2f
            drawContext.canvas.nativeCanvas.drawText(
                label, x, h + 36f, labelPaint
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
private fun SimpleBarChart(
    values: List<Float>,
    labels: List<String>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    Canvas(modifier = modifier.padding(bottom = 24.dp, start = 4.dp, end = 4.dp, top = 8.dp)) {
        val w = size.width
        val h = size.height
        val n = values.size.coerceAtLeast(1)
        val slotW = w / n
        val barW  = slotW * 0.65f
        val labelPaint = android.graphics.Paint().apply {
            color     = android.graphics.Color.GRAY
            textSize  = 36f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val valuePaint = android.graphics.Paint().apply {
            color          = android.graphics.Color.WHITE
            textSize       = 34f
            textAlign      = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        values.forEachIndexed { i, v ->
            val barH  = h * (v / maxVal)
            val left  = i * slotW + (slotW - barW) / 2f
            val cx    = i * slotW + slotW / 2f
            drawRect(barColor, topLeft = Offset(left, h - barH), size = Size(barW, barH))
            // value label centered inside bar
            if (barH > 44f && v > 0f) {
                val ty = h - barH / 2f + valuePaint.textSize / 3f
                drawContext.canvas.nativeCanvas.drawText(v.toInt().toString(), cx, ty, valuePaint)
            }
            drawContext.canvas.nativeCanvas.drawText(labels.getOrElse(i) { "" }, cx, h + 40f, labelPaint)
        }
    }
}

@Composable
private fun SimpleStackedBarChart(
    groups: List<List<Float>>,
    groupLabels: List<String>,
    barColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val maxVal = groups.map { it.sum() }.maxOrNull()?.takeIf { it > 0f } ?: 1f
    Canvas(modifier = modifier.padding(bottom = 24.dp, start = 4.dp, end = 4.dp, top = 8.dp)) {
        val w = size.width
        val h = size.height
        val n = groups.size.coerceAtLeast(1)
        val slotW = w / n
        val barW  = slotW * 0.65f
        val labelPaint = android.graphics.Paint().apply {
            color     = android.graphics.Color.GRAY
            textSize  = 36f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val valuePaint = android.graphics.Paint().apply {
            color          = android.graphics.Color.WHITE
            textSize       = 30f
            textAlign      = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        val dividerPaint = android.graphics.Paint().apply {
            color       = android.graphics.Color.WHITE
            strokeWidth = 2f
        }
        groups.forEachIndexed { gi, segments ->
            val left = gi * slotW + (slotW - barW) / 2f
            val cx   = gi * slotW + slotW / 2f
            var bottom = h
            segments.forEachIndexed { si, v ->
                val segH = h * (v / maxVal)
                if (segH > 0f) {
                    drawRect(barColors.getOrElse(si) { Color.Gray }, topLeft = Offset(left, bottom - segH), size = Size(barW, segH))
                    // white divider line between segments
                    if (si > 0) {
                        drawContext.canvas.nativeCanvas.drawLine(left, bottom, left + barW, bottom, dividerPaint)
                    }
                    // value label centered inside segment
                    if (segH > 38f && v > 0f) {
                        val ty = bottom - segH / 2f + valuePaint.textSize / 3f
                        drawContext.canvas.nativeCanvas.drawText(v.toInt().toString(), cx, ty, valuePaint)
                    }
                }
                bottom -= segH
            }
            drawContext.canvas.nativeCanvas.drawText(groupLabels.getOrElse(gi) { "" }, cx, h + 40f, labelPaint)
        }
    }
}

@Composable
private fun SimpleDonutChart(
    values: List<Float>,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val total = values.sum().takeIf { it > 0f } ?: 1f
    Canvas(modifier = modifier) {
        val stroke     = size.minDimension * 0.30f
        val radius     = (size.minDimension - stroke) / 2f
        val center     = Offset(size.width / 2f, size.height / 2f)
        var startAngle = -90f

        val pctPaint = android.graphics.Paint().apply {
            color          = android.graphics.Color.WHITE
            textSize       = stroke * 0.36f
            textAlign      = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        val totalPaint = android.graphics.Paint().apply {
            color          = android.graphics.Color.DKGRAY
            textSize       = stroke * 0.48f
            textAlign      = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
        }
        val totalLabelPaint = android.graphics.Paint().apply {
            color     = android.graphics.Color.GRAY
            textSize  = stroke * 0.28f
            textAlign = android.graphics.Paint.Align.CENTER
        }

        values.forEachIndexed { i, v ->
            val sweep    = 360f * (v / total)
            val midAngle = startAngle + sweep / 2f
            drawArc(
                color      = colors.getOrElse(i) { Color.Gray },
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter  = false,
                topLeft    = Offset(center.x - radius, center.y - radius),
                size       = Size(radius * 2f, radius * 2f),
                style      = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Butt)
            )
            // percentage label on arc midpoint
            if (sweep > 18f && v > 0f) {
                val rad = Math.toRadians(midAngle.toDouble())
                val tx  = center.x + (radius * Math.cos(rad)).toFloat()
                val ty  = center.y + (radius * Math.sin(rad)).toFloat() + pctPaint.textSize / 3f
                val pct = (v / total * 100).toInt()
                drawContext.canvas.nativeCanvas.drawText("$pct%", tx, ty, pctPaint)
            }
            startAngle += sweep
        }

        // Total count in center hole
        drawContext.canvas.nativeCanvas.drawText(
            total.toInt().toString(),
            center.x,
            center.y + totalPaint.textSize / 3f,
            totalPaint
        )
        drawContext.canvas.nativeCanvas.drawText(
            "total",
            center.x,
            center.y + totalPaint.textSize / 3f + totalLabelPaint.textSize + 2f,
            totalLabelPaint
        )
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
        Color(0xFFEF4444), // red       — Pothole
        Color(0xFF3B82F6), // blue      — Alligator Crack
        Color(0xFF10B981), // green     — Longitudinal Crack
        Color(0xFFF59E0B), // amber     — Transverse Crack
        Color(0xFF8B5CF6)  // purple    — Other
    )
    return types.mapIndexed { i, _ -> palette[i % palette.size] }
}
