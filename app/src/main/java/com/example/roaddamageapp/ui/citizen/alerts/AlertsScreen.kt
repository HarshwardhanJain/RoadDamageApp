package com.example.roaddamageapp.ui.citizen.alerts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.AlertResponse
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.StatusError
import com.example.roaddamageapp.ui.theme.StatusSuccess
import com.example.roaddamageapp.ui.theme.StatusWarning
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

// ── Alert type meta ───────────────────────────────────────────────────────────

private enum class AlertType {
    APPROVED, REJECTED, WARNING, BANNED, INFO
}

private fun alertType(title: String): AlertType = when {
    title.contains("Approved", ignoreCase = true)            -> AlertType.APPROVED
    title.contains("Rejected", ignoreCase = true)            -> AlertType.REJECTED
    title.contains("Banned",   ignoreCase = true)            -> AlertType.BANNED
    title.contains("Warning",  ignoreCase = true)            -> AlertType.WARNING
    else                                                      -> AlertType.INFO
}

@Composable
private fun alertColors(type: AlertType): Triple<Color, Color, Color> {
    // Triple(accentColor, iconBg, iconTint)
    return when (type) {
        AlertType.APPROVED -> Triple(StatusSuccess,                   StatusSuccess.copy(alpha = 0.12f), StatusSuccess)
        AlertType.REJECTED -> Triple(StatusError,                     StatusError.copy(alpha = 0.12f),   StatusError)
        AlertType.BANNED   -> Triple(StatusError,                     StatusError.copy(alpha = 0.18f),   StatusError)
        AlertType.WARNING  -> Triple(StatusWarning,                   StatusWarning.copy(alpha = 0.13f), StatusWarning)
        AlertType.INFO     -> Triple(BrandBlue,                       BrandBlue.copy(alpha = 0.12f),     BrandBlue)
    }
}

private fun alertIcon(type: AlertType): Int = when (type) {
    AlertType.APPROVED           -> R.drawable.approved
    AlertType.REJECTED           -> R.drawable.rejected
    AlertType.BANNED, AlertType.WARNING -> R.drawable.warning
    AlertType.INFO               -> R.drawable.alerts
}

private fun alertLabel(type: AlertType): String = when (type) {
    AlertType.APPROVED -> "APPROVED"
    AlertType.REJECTED -> "REJECTED"
    AlertType.BANNED   -> "BANNED"
    AlertType.WARNING  -> "WARNING"
    AlertType.INFO     -> "NOTICE"
}

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(viewModel: AlertsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Reload when the user navigates back to this screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadAlerts()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Poll every 30 s while the screen is visible
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            viewModel.loadAlerts()
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Notifications", fontWeight = FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { viewModel.loadAlerts() }) { Text("Refresh") }
                }
            )
        }
    ) { padding ->
        when {
            state.loading -> FullScreenLoading(modifier = Modifier.fillMaxSize().padding(padding))

            state.error != null -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.loadAlerts() }, shape = RoundedCornerShape(8.dp)) { Text("Retry") }
                }
            }

            state.alerts.isEmpty() -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(BrandBlue.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter           = painterResource(id = R.drawable.no_notification),
                            contentDescription = null,
                            tint              = BrandBlue,
                            modifier          = Modifier.size(48.dp)
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("No Notifications", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You're all caught up! No new notifications.",
                        fontSize  = 14.sp,
                        color     = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier  = Modifier.padding(horizontal = 40.dp)
                    )
                }
            }

            else -> LazyColumn(
                modifier        = Modifier.fillMaxSize().padding(padding),
                contentPadding  = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.alerts, key = { it.id }) { alert ->
                    AlertCard(alert = alert, onRead = { viewModel.markRead(alert.id) })
                }
            }
        }
    }
}

// ── Card ──────────────────────────────────────────────────────────────────────

@Composable
private fun AlertCard(alert: AlertResponse, onRead: () -> Unit) {
    // Delay marking as read so user briefly sees the unread highlight before it fades
    LaunchedEffect(alert.id) {
        if (!alert.isRead) {
            delay(1200)
            onRead()
        }
    }

    val type                       = alertType(alert.title)
    val (accent, iconBg, iconTint) = alertColors(type)

    val animSpec = tween<Color>(durationMillis = 600)

    val cardBg by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface,
        animationSpec = animSpec, label = "cardBg"
    )
    val accentAnimated by animateColorAsState(
        targetValue   = if (alert.isRead) accent.copy(alpha = 0.35f) else accent,
        animationSpec = animSpec, label = "accent"
    )
    val iconBgAnimated by animateColorAsState(
        targetValue   = if (alert.isRead) accent.copy(alpha = 0.06f) else iconBg,
        animationSpec = animSpec, label = "iconBg"
    )
    val iconTintAnimated by animateColorAsState(
        targetValue   = if (alert.isRead) accent.copy(alpha = 0.4f) else iconTint,
        animationSpec = animSpec, label = "iconTint"
    )
    val titleColor by animateColorAsState(
        targetValue   = if (alert.isRead)
            MaterialTheme.colorScheme.onSurfaceVariant
        else
            MaterialTheme.colorScheme.onSurface,
        animationSpec = animSpec, label = "titleColor"
    )
    val bodyColor by animateColorAsState(
        targetValue   = if (alert.isRead)
            MaterialTheme.colorScheme.onSurfaceVariant
        else
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.87f),
        animationSpec = animSpec, label = "bodyColor"
    )

    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (alert.isRead) 0.dp else 3.dp),
        colors    = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {

            // Left accent strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        color = accentAnimated,
                        shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)
                    )
            )

            // Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {

                // Top row: type badge + unread dot + date
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    // Type label chip
                    Surface(
                        color  = if (alert.isRead) accent.copy(alpha = 0.1f) else accent.copy(alpha = 0.15f),
                        shape  = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text     = alertLabel(type),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color    = if (alert.isRead) accent.copy(alpha = 0.6f) else accent,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text     = formatAlertDate(alert.createdAt),
                            fontSize = 11.sp,
                            color    = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Unread dot
                        if (!alert.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(accent, CircleShape)
                            )
                        }
                    }
                }

                // Title + icon row
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier         = Modifier
                            .size(38.dp)
                            .background(iconBgAnimated, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter           = painterResource(alertIcon(type)),
                            contentDescription = null,
                            tint              = iconTintAnimated,
                            modifier          = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text       = alert.title,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 15.sp,
                        color      = titleColor
                    )
                }

                // Divider
                HorizontalDivider(
                    color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp
                )

                // Message body
                Text(
                    text       = alert.message,
                    fontSize   = 13.sp,
                    lineHeight = 19.sp,
                    color      = bodyColor
                )
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatAlertDate(iso: String): String {
    val formatter = DateTimeFormatter.ofPattern("hh:mm a, dd MMM", Locale.getDefault())
    val localZone = ZoneId.systemDefault()
    return try {
        formatter.format(OffsetDateTime.parse(iso).atZoneSameInstant(localZone))
    } catch (_: Exception) {
        try {
            formatter.format(LocalDateTime.parse(iso).atZone(localZone))
        } catch (_: Exception) { "" }
    }
}
