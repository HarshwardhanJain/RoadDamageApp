package com.example.roaddamageapp.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.data.model.AdminUserResponse
import com.example.roaddamageapp.ui.components.FullScreenLoading
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.ui.theme.StatusError
import com.example.roaddamageapp.ui.theme.StatusWarning

// Action colors
private val ColorWarn      = Color(0xFFF59E0B)   // amber
private val ColorBan       = Color(0xFFDC2626)   // red
private val ColorUnban     = Color(0xFF16A34A)   // green
private val ColorMakeAdmin = BrandBlue           // blue
private val ColorRemove    = Color(0xFFD97706)   // orange-amber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    currentUserEmail: String = "",
    currentUserRole: String = "",
    viewModel: AdminViewModel = hiltViewModel()
) {
    val state by viewModel.usersState.collectAsStateWithLifecycle()
    val isSuperAdmin = currentUserRole == "super_admin"

    LaunchedEffect(Unit) { viewModel.loadUsers() }

    var selectedTab  by remember { mutableIntStateOf(0) }
    var searchQuery  by remember { mutableStateOf("") }

    // Reset search when switching tabs
    LaunchedEffect(selectedTab) { searchQuery = "" }

    val allUsers = state.users

    val visibleUsers = remember(allUsers, selectedTab, searchQuery) {
        // super_admin users appear in the Admins tab
        val list = if (selectedTab == 0)
            allUsers.filter { it.role == "admin" || it.role == "super_admin" }
        else
            allUsers.filter { it.role == "citizen" }

        if (searchQuery.isBlank()) list
        else {
            val q = searchQuery.trim().lowercase()
            list.filter {
                it.name.lowercase().contains(q) || it.email.lowercase().contains(q)
            }
        }
    }

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(state.actionSuccess) {
        val msg = state.actionSuccess
        if (msg != null) {
            snackbarHost.showSnackbar(msg)
            viewModel.clearActionSuccess()
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title   = { Text("Users", fontWeight = FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { viewModel.loadUsers(force = true) }) { Text("Refresh") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Admins / Citizens tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor   = MaterialTheme.colorScheme.surface,
                contentColor     = Color.Black
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick  = { selectedTab = 0 },
                    text     = {
                        Text(
                            "Admins",
                            fontWeight = if (selectedTab == 0) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick  = { selectedTab = 1 },
                    text     = {
                        Text(
                            "Citizens",
                            fontWeight = if (selectedTab == 1) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
            }

            // Search bar
            OutlinedTextField(
                value         = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder   = {
                    Text(
                        if (selectedTab == 0) "Search admins…" else "Search citizens…",
                        fontSize = 13.sp
                    )
                },
                leadingIcon   = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier           = Modifier.size(18.dp),
                        tint               = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                },
                singleLine    = true,
                modifier      = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape         = RoundedCornerShape(24.dp),
                colors        = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor      = BrandBlue,
                    unfocusedBorderColor    = MaterialTheme.colorScheme.outline,
                    focusedContainerColor   = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedTextColor        = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor      = MaterialTheme.colorScheme.onSurface,
                    cursorColor             = BrandBlue
                )
            )

            when {
                state.loading -> FullScreenLoading(modifier = Modifier.fillMaxSize())

                state.error != null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadUsers() }, shape = RoundedCornerShape(8.dp)) { Text("Retry") }
                    }
                }

                visibleUsers.isEmpty() -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (searchQuery.isBlank()) "No ${if (selectedTab == 0) "admins" else "citizens"}"
                        else "No results",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> LazyColumn(
                    modifier            = Modifier.fillMaxSize(),
                    contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleUsers, key = { it.id }) { user ->
                        UserCard(
                            user           = user,
                            isSelf         = user.email == currentUserEmail,
                            isSuperAdmin   = isSuperAdmin,
                            onWarn         = { reason -> viewModel.warnUser(user.id, reason) },
                            onBan          = { reason, isPermanent, banUntilMs ->
                                viewModel.banUser(user.id, reason, isPermanent, banUntilMs)
                            },
                            onUnban        = { viewModel.unbanUser(user.id) },
                            onMakeAdmin    = { viewModel.makeAdmin(user.id) },
                            onRemoveAdmin  = { viewModel.removeAdmin(user.id) }
                        )
                    }
                }
            }
        }
    }
}

private enum class TrustLevel { GOLD, RED_FLAG, NEUTRAL }

private fun trustLevel(user: AdminUserResponse): TrustLevel {
    val total  = user.reportCount
    val false_ = user.falseReportCount
    return when {
        total >= 5 && (false_.toFloat() / total) < 0.10f                  -> TrustLevel.GOLD
        false_ >= 3 || (total > 0 && (false_.toFloat() / total) > 0.30f) -> TrustLevel.RED_FLAG
        else                                                               -> TrustLevel.NEUTRAL
    }
}

@Composable
private fun UserCard(
    user: AdminUserResponse,
    isSelf: Boolean = false,
    isSuperAdmin: Boolean = false,
    onWarn: (String) -> Unit,
    onBan: (String, Boolean, Long?) -> Unit,
    onUnban: () -> Unit,
    onMakeAdmin: () -> Unit = {},
    onRemoveAdmin: () -> Unit = {}
) {
    var showWarnDialog        by remember { mutableStateOf(false) }
    var showBanDialog         by remember { mutableStateOf(false) }
    var showMakeAdminDialog   by remember { mutableStateOf(false) }
    var showRemoveAdminDialog by remember { mutableStateOf(false) }
    var reasonText            by remember { mutableStateOf("") }

    if (showWarnDialog) {
        ReasonDialog(
            title          = "Warn ${user.name}",
            reason         = reasonText,
            onReasonChange = { reasonText = it },
            onConfirm      = { reason -> onWarn(reason); showWarnDialog = false; reasonText = "" },
            onDismiss      = { showWarnDialog = false; reasonText = "" }
        )
    }

    if (showBanDialog) {
        BanDialog(
            userName  = user.name,
            onConfirm = { reason, isPermanent, banUntilMs ->
                onBan(reason, isPermanent, banUntilMs)
                showBanDialog = false
            },
            onDismiss = { showBanDialog = false }
        )
    }

    if (showMakeAdminDialog) {
        AlertDialog(
            onDismissRequest = { showMakeAdminDialog = false },
            title            = { Text("Make Admin", fontWeight = FontWeight.SemiBold) },
            text             = {
                Text("Promote ${user.name} to admin? They will gain all admin privileges.")
            },
            confirmButton    = {
                Button(
                    onClick = { onMakeAdmin(); showMakeAdminDialog = false },
                    colors  = ButtonDefaults.buttonColors(containerColor = ColorMakeAdmin),
                    shape   = RoundedCornerShape(8.dp)
                ) { Text("Promote") }
            },
            dismissButton    = {
                TextButton(onClick = { showMakeAdminDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemoveAdminDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveAdminDialog = false },
            title            = { Text("Remove Admin", fontWeight = FontWeight.SemiBold) },
            text             = {
                Text("Remove admin role from ${user.name}? They will become a citizen.")
            },
            confirmButton    = {
                Button(
                    onClick = { onRemoveAdmin(); showRemoveAdminDialog = false },
                    colors  = ButtonDefaults.buttonColors(containerColor = ColorRemove),
                    shape   = RoundedCornerShape(8.dp)
                ) { Text("Confirm") }
            },
            dismissButton    = {
                TextButton(onClick = { showRemoveAdminDialog = false }) { Text("Cancel") }
            }
        )
    }

    val trust = trustLevel(user)
    val isAdminUser = user.role == "admin" || user.role == "super_admin"

    Card(
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp),
        colors    = if (user.isBanned)
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(user.name, fontWeight = FontWeight.SemiBold)
                        if (user.role == "super_admin") {
                            Surface(
                                shape  = RoundedCornerShape(4.dp),
                                color  = BrandBlue.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    "Super Admin",
                                    modifier   = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize   = 10.sp,
                                    color      = BrandBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        when (trust) {
                            TrustLevel.GOLD -> Icon(
                                Icons.Default.Star,
                                contentDescription = "Trusted reporter",
                                tint               = Color(0xFFF59E0B),
                                modifier           = Modifier.size(16.dp)
                            )
                            TrustLevel.RED_FLAG -> Icon(
                                Icons.Default.Warning,
                                contentDescription = "High false report rate",
                                tint               = MaterialTheme.colorScheme.error,
                                modifier           = Modifier.size(16.dp)
                            )
                            TrustLevel.NEUTRAL -> Unit
                        }
                    }
                    Text(
                        user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            if (!isAdminUser) {
                Text(
                    "Reports: ${user.reportCount}  •  False: ${user.falseReportCount}  •  Warnings: ${user.warningCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (user.isBanned) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "BANNED",
                    color      = MaterialTheme.colorScheme.error,
                    style      = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!isSelf) {
                // Regular admin cannot act on super_admin accounts
                val canActOnUser = isSuperAdmin || user.role != "super_admin"

                Spacer(Modifier.height(8.dp))

                if (user.isBanned) {
                    // Unban — green
                    Button(
                        onClick = onUnban,
                        colors  = ButtonDefaults.buttonColors(containerColor = ColorUnban),
                        shape   = RoundedCornerShape(8.dp)
                    ) { Text("Unban", color = Color.White) }
                } else {
                    // Row 1: Role-change button (super_admin only) — full width so it never overflows
                    if (isSuperAdmin) {
                        if (isAdminUser) {
                            Button(
                                onClick  = { showRemoveAdminDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors   = ButtonDefaults.buttonColors(containerColor = ColorRemove),
                                shape    = RoundedCornerShape(8.dp)
                            ) { Text("Remove Admin", color = Color.White) }
                        } else {
                            Button(
                                onClick  = { showMakeAdminDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors   = ButtonDefaults.buttonColors(containerColor = ColorMakeAdmin),
                                shape    = RoundedCornerShape(8.dp)
                            ) { Text("Make Admin", color = Color.White) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    if (canActOnUser) {
                        if (isAdminUser) {
                            // Admins/super admins: Ban only
                            Button(
                                onClick  = { showBanDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors   = ButtonDefaults.buttonColors(containerColor = ColorBan),
                                shape    = RoundedCornerShape(8.dp)
                            ) { Text("Ban", color = Color.White) }
                        } else {
                            // Citizens: Warn + Ban
                            Row(
                                modifier              = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick  = { showWarnDialog = true },
                                    modifier = Modifier.weight(1f),
                                    border   = BorderStroke(1.dp, ColorWarn),
                                    colors   = ButtonDefaults.outlinedButtonColors(contentColor = ColorWarn),
                                    shape    = RoundedCornerShape(8.dp)
                                ) { Text("Warn") }
                                Button(
                                    onClick  = { showBanDialog = true },
                                    modifier = Modifier.weight(1f),
                                    colors   = ButtonDefaults.buttonColors(containerColor = ColorBan),
                                    shape    = RoundedCornerShape(8.dp)
                                ) { Text("Ban", color = Color.White) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasonDialog(
    title: String,
    reason: String,
    onReasonChange: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    // Extract name from "Warn John Doe" → "John Doe"
    val userName = title.removePrefix("Warn").trim()

    Dialog(
        onDismissRequest = onDismiss,
        properties       = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier  = Modifier.fillMaxWidth(0.93f),
            shape     = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp),
            colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier            = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier         = Modifier
                            .size(44.dp)
                            .background(StatusWarning.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector       = Icons.Default.Warning,
                            contentDescription = null,
                            tint              = StatusWarning,
                            modifier          = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            "Issue Warning",
                            fontWeight = FontWeight.Bold,
                            fontSize   = 17.sp
                        )
                        if (userName.isNotBlank()) {
                            Text(
                                "To: $userName",
                                fontSize = 12.sp,
                                color    = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Reason field
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Warning Reason",
                        fontSize   = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value         = reason,
                        onValueChange = onReasonChange,
                        placeholder   = { Text("Describe the reason for this warning…") },
                        modifier      = Modifier.fillMaxWidth(),
                        shape         = RoundedCornerShape(10.dp),
                        minLines      = 3,
                        maxLines      = 5
                    )
                }

                // Actions
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape   = RoundedCornerShape(10.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick  = { if (reason.isNotBlank()) onConfirm(reason) },
                        enabled  = reason.isNotBlank(),
                        shape    = RoundedCornerShape(10.dp),
                        colors   = ButtonDefaults.buttonColors(containerColor = StatusWarning)
                    ) {
                        Text("Issue Warning", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BanDialog(
    userName: String,
    onConfirm: (reason: String, isPermanent: Boolean, banUntilMs: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var reason       by remember { mutableStateOf("") }
    var isPermanent  by remember { mutableStateOf(true) }
    var selectedDays by remember { mutableStateOf<Int?>(null) }

    val DURATION_OPTIONS = listOf(7 to "7 days", 30 to "30 days", 90 to "90 days")
    val canConfirm = reason.isNotBlank() && (isPermanent || selectedDays != null)

    Dialog(
        onDismissRequest = onDismiss,
        properties       = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier  = Modifier.fillMaxWidth(0.93f),
            shape     = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp),
            colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier            = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier         = Modifier
                            .size(44.dp)
                            .background(StatusError.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector       = Icons.Default.Block,
                            contentDescription = null,
                            tint              = StatusError,
                            modifier          = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            "Ban User",
                            fontWeight = FontWeight.Bold,
                            fontSize   = 17.sp
                        )
                        if (userName.isNotBlank()) {
                            Text(
                                "Account: $userName",
                                fontSize = 12.sp,
                                color    = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Reason field
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Ban Reason",
                        fontSize   = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value         = reason,
                        onValueChange = { reason = it },
                        placeholder   = { Text("Describe the reason for banning this user…") },
                        modifier      = Modifier.fillMaxWidth(),
                        shape         = RoundedCornerShape(10.dp),
                        minLines      = 2,
                        maxLines      = 4
                    )
                }

                // Duration
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text("Permanent Ban", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked         = isPermanent,
                            onCheckedChange = { isPermanent = it; selectedDays = null },
                            colors          = SwitchDefaults.colors(checkedThumbColor = StatusError, checkedTrackColor = StatusError.copy(alpha = 0.4f))
                        )
                    }
                    if (!isPermanent) {
                        Text(
                            "Ban Duration",
                            fontSize   = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color      = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DURATION_OPTIONS.forEach { (days, label) ->
                                FilterChip(
                                    selected = selectedDays == days,
                                    onClick  = { selectedDays = days },
                                    label    = { Text(label, fontSize = 12.sp) },
                                    shape    = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }

                // Actions
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape   = RoundedCornerShape(10.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (canConfirm) {
                                val banUntilMs = if (!isPermanent && selectedDays != null)
                                    System.currentTimeMillis() + selectedDays!! * 86_400_000L
                                else null
                                onConfirm(reason, isPermanent, banUntilMs)
                            }
                        },
                        enabled = canConfirm,
                        shape   = RoundedCornerShape(10.dp),
                        colors  = ButtonDefaults.buttonColors(containerColor = StatusError)
                    ) {
                        Text("Ban User", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
