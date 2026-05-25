package com.example.roaddamageapp.ui.main

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.example.roaddamageapp.R
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.roaddamageapp.ui.admin.AdminDashboardScreen
import com.example.roaddamageapp.ui.admin.AdminSubmissionsScreen
import com.example.roaddamageapp.ui.admin.AdminUsersScreen
import com.example.roaddamageapp.ui.citizen.alerts.AlertsScreen
import com.example.roaddamageapp.ui.citizen.complaint.ComplaintDetailScreen
import com.example.roaddamageapp.ui.citizen.complaint.ComplaintListScreen
import com.example.roaddamageapp.ui.citizen.complaint.CreateComplaintScreen
import com.example.roaddamageapp.ui.citizen.survey.CreateSurveyScreen
import com.example.roaddamageapp.ui.citizen.survey.SurveyDetailScreen
import com.example.roaddamageapp.ui.citizen.home.HomeViewModel
import com.example.roaddamageapp.ui.admin.AdminMapScreen
import com.example.roaddamageapp.ui.admin.AdminMapViewModel
import com.example.roaddamageapp.ui.citizen.map.CitizenMapScreen
import com.example.roaddamageapp.ui.shared.profile.ProfileScreen
import com.example.roaddamageapp.ui.citizen.recording.RecordingScreen
import com.example.roaddamageapp.ui.theme.BrandBlue
import com.example.roaddamageapp.util.UserSession
import com.example.roaddamageapp.ui.admin.AdminAnalyticsScreen
import com.example.roaddamageapp.ui.admin.AdminReportScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val BUBBLE_RADIUS = 24.dp
private val BAR_HEIGHT = 64.dp

private data class BottomNavItem(
    val route: String,
    @param:DrawableRes val iconRes: Int,
    val label: String
)

// ─── Staff shell (admin) — 5 wavy tabs ──────────────────────────────────────

private val STAFF_NAV_ITEMS = listOf(
    BottomNavItem("home",        R.drawable.dashboard,    "Dashboard"),
    BottomNavItem("map",         R.drawable.map,          "Map"),
    BottomNavItem("submissions", R.drawable.submissions_admin,  "Submissions"),
    BottomNavItem("admin_users", R.drawable.user_management, "Users"),
    BottomNavItem("settings",    R.drawable.profile,      "Profile")
)

// ─── Citizen shell — 4 wavy tabs + center FAB ───────────────────────────────

private val CITIZEN_TAB_ITEMS = listOf(
    BottomNavItem("home", R.drawable.home, "Home"),
    BottomNavItem("complaints", R.drawable.submissions, "Submissions"),
    // slot 2 = FAB (not a tab item)
    BottomNavItem("alerts", R.drawable.alerts, "Alerts"),
    BottomNavItem("profile", R.drawable.profile, "Profile")
)

// Maps route → 5-slot index in the citizen nav (slot 2 = FAB).
// Routes omitted from this map ("report", "create_course", "recording/{courseId}") keep the
// bubble on whichever tab was last selected before the user entered those screens.
private val CITIZEN_ROUTE_TO_SLOT = mapOf(
    "home" to 0,
    "complaints" to 1,
    "surveys" to 1,
    "complaints/detail/{complaintId}" to 1,
    "surveys/detail/{courseId}" to 1,
    "alerts" to 3,
    "profile" to 4
)

// ─── Entry point ─────────────────────────────────────────────────────────────

@Composable
fun MainShell(
    onLogout: () -> Unit,
    userSession: UserSession,
    shellViewModel: MainShellViewModel = hiltViewModel()
) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showGpsDialog  by remember { mutableStateOf(false) }
    val isOnline by shellViewModel.isOnline.collectAsStateWithLifecycle(initialValue = true)

    // Check GPS on every resume (covers app launch + return from Settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val lm = context.getSystemService(LocationManager::class.java)
                if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) {
                    showGpsDialog = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showGpsDialog) {
        AlertDialog(
            onDismissRequest = { showGpsDialog = false },
            title   = { Text("GPS Required") },
            text    = { Text("This app needs GPS to record locations. Please enable it in Settings.") },
            confirmButton = {
                TextButton(onClick = {
                    showGpsDialog = false
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) { Text("Open Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showGpsDialog = false }) { Text("Later") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !isOnline,
            enter   = expandVertically(),
            exit    = shrinkVertically()
        ) {
            Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Row(
                    modifier              = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter            = painterResource(R.drawable.ic_wifi_off),
                        contentDescription = null,
                        tint               = MaterialTheme.colorScheme.onErrorContainer,
                        modifier           = Modifier.size(18.dp)
                    )
                    Text(
                        "You are offline — some features may be unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (userSession.userRole == "citizen") {
                CitizenShell(
                    onLogout = onLogout,
                    userSession = userSession
                )
            } else {
                StaffShell(
                    onLogout = onLogout,
                    userSession = userSession
                )
            }
        }
    }
}

// ─── Citizen shell ────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CitizenShell(
    onLogout: () -> Unit,
    userSession: UserSession,
    viewModel: HomeViewModel = hiltViewModel()
) {
    // Clear the persisted token before handing control back to AppNav
    LaunchedEffect(Unit) {
        viewModel.logoutEvent.collect { onLogout() }
    }

    val innerNav = rememberNavController()
    val backStackEntry by innerNav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    // Bubble stays on the last real tab when entering overlay screens (report, recording, etc.)
    var lastTabSlot by remember { mutableStateOf(0) }
    val selectedSlot = CITIZEN_ROUTE_TO_SLOT[currentRoute] ?: lastTabSlot
    LaunchedEffect(currentRoute) {
        CITIZEN_ROUTE_TO_SLOT[currentRoute]?.let { lastTabSlot = it }
    }

    val isFullScreenRoute = currentRoute == "create_course" || currentRoute == "recording/{courseId}"

    var showFabSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    var pendingMapFocus by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pendingSurveyTrackId by remember { mutableStateOf<Long?>(null) }
    var mapResetKey by remember { mutableStateOf(0) }
    var prevRoute by remember { mutableStateOf<String?>(null) }

    // Reset map to default zoom/center when navigating back to Home without a pending focus
    LaunchedEffect(currentRoute) {
        if (currentRoute == "home"
            && prevRoute != null && prevRoute != "home"
            && pendingMapFocus == null && pendingSurveyTrackId == null
        ) {
            mapResetKey++
        }
        prevRoute = currentRoute
    }

    // Unsaved-changes guard for detail screens
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var pendingNavSlot by remember { mutableStateOf<Int?>(null) }
    val saveActionRef = remember { mutableStateOf<(() -> Unit)?>(null) }
    val discardSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isOnDetail = currentRoute in setOf(
        "complaints/detail/{complaintId}", "surveys/detail/{courseId}"
    )

    fun navigateToSlot(slot: Int) {
        val route = when (slot) {
            0    -> "home"
            1    -> "complaints"   // always land on complaint list, never survey/detail
            3    -> "alerts"
            else -> "profile"
        }
        // Home (0) and Submissions (1) never save/restore — map re-centres, list shows fresh.
        // Alerts (3) and Profile (4) preserve scroll/input state across tab switches.
        val keepState = slot == 3 || slot == 4
        innerNav.navigate(route) {
            popUpTo(innerNav.graph.findStartDestination().id) {
                inclusive  = false
                saveState  = keepState
            }
            launchSingleTop = true
            restoreState    = keepState
        }
    }

    if (pendingNavSlot != null) {
        ModalBottomSheet(
            onDismissRequest = { pendingNavSlot = null },
            sheetState = discardSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    "You have unsaved changes",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            saveActionRef.value?.invoke()
                            hasUnsavedChanges = false
                            val slot = pendingNavSlot!!
                            pendingNavSlot = null
                            navigateToSlot(slot)
                        }
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(BrandBlue.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Save Changes", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Save and leave this page", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            hasUnsavedChanges = false
                            val slot = pendingNavSlot!!
                            pendingNavSlot = null
                            navigateToSlot(slot)
                        }
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Discard Changes", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Leave without saving", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                    }
                }
            }
        }
    }

    // Clear unsaved flag when we leave detail screens
    LaunchedEffect(currentRoute) {
        if (!isOnDetail) {
            hasUnsavedChanges = false
            saveActionRef.value = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = innerNav,
            startDestination = "home",
            enterTransition = { fadeIn(animationSpec = tween(80)) },
            exitTransition  = { fadeOut(animationSpec = tween(80)) },
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isFullScreenRoute) Modifier.padding(bottom = BAR_HEIGHT + BUBBLE_RADIUS)
                    else Modifier
                )
        ) {
            composable("home") { Box(Modifier.fillMaxSize()) }
            composable("complaints") {
                ComplaintListScreen(
                    onNewComplaint = { innerNav.navigate("report") },
                    onBack = null,
                    onViewOnMap = { lat, lng ->
                        pendingMapFocus = lat to lng
                        innerNav.navigate("home") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onViewTrackOnMap = { courseId ->
                        pendingSurveyTrackId = courseId
                        innerNav.navigate("home") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onEditComplaint = { id -> innerNav.navigate("complaints/detail/$id") },
                    onEditCourse    = { id -> innerNav.navigate("surveys/detail/$id") }
                )
            }
            composable("report") {
                CreateComplaintScreen(
                    onBack = { innerNav.popBackStack() },
                    onSubmitSuccess = {
                        innerNav.navigate("complaints") {
                            popUpTo("report") { inclusive = true }
                        }
                    }
                )
            }
            composable(
                route = "complaints/detail/{complaintId}",
                arguments = listOf(navArgument("complaintId") { type = NavType.LongType })
            ) { back ->
                ComplaintDetailScreen(
                    complaintId          = back.arguments!!.getLong("complaintId"),
                    onBack               = {
                        innerNav.navigate("complaints") {
                            popUpTo(innerNav.graph.findStartDestination().id) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onHasChanges         = { hasUnsavedChanges = it },
                    onRegisterSaveAction = { saveActionRef.value = it }
                )
            }
            composable(
                route = "surveys/detail/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.LongType })
            ) { back ->
                SurveyDetailScreen(
                    courseId = back.arguments!!.getLong("courseId"),
                    onBack   = {
                        innerNav.navigate("surveys") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState    = true
                        }
                    }
                )
            }
            composable("alerts") {
                AlertsScreen()
            }
            composable("profile") {
                ProfileScreen(userSession = userSession, onLogout = onLogout)
            }
            composable("surveys") {
                ComplaintListScreen(
                    onNewComplaint = { innerNav.navigate("report") },
                    onBack = null,
                    initialTab = 1,
                    onViewOnMap = { lat, lng ->
                        pendingMapFocus = lat to lng
                        innerNav.navigate("home") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    },
                    onViewTrackOnMap = { courseId ->
                        pendingSurveyTrackId = courseId
                        innerNav.navigate("home") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    },
                    onEditComplaint = { id -> innerNav.navigate("complaints/detail/$id") },
                    onEditCourse    = { id -> innerNav.navigate("surveys/detail/$id") }
                )
            }
            composable("create_course") {
                CreateSurveyScreen(
                    onCourseCreated = { courseId ->
                        innerNav.navigate("recording/$courseId") {
                            popUpTo("create_course") { inclusive = true }
                        }
                    },
                    onBack = { innerNav.popBackStack() }
                )
            }
            composable(
                route = "recording/{courseId}",
                arguments = listOf(navArgument("courseId") { type = NavType.LongType })
            ) { back ->
                val courseId = back.arguments?.getLong("courseId") ?: -1L
                RecordingScreen(
                    courseId = courseId,
                    onBack   = { innerNav.popBackStack() },
                    onSubmitSuccess = {
                        innerNav.navigate("surveys") {
                            popUpTo("home") { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        // Always-alive map: keeps the AndroidView in composition so tiles don't reload on every tab switch.
        // size(0.dp) makes it invisible without removing it from the composition tree.
        Box(
            modifier = if (currentRoute == "home")
                Modifier.fillMaxSize().padding(bottom = BAR_HEIGHT + BUBBLE_RADIUS)
            else
                Modifier.size(0.dp)
        ) {
            CitizenMapScreen(
                onBack = null,
                focusPoint = pendingMapFocus,
                onFocusConsumed = { pendingMapFocus = null },
                focusSurveyTrackId = pendingSurveyTrackId,
                onSurveyTrackConsumed = { pendingSurveyTrackId = null },
                resetKey = mapResetKey
            )
        }

        if (!isFullScreenRoute) CitizenBottomNav(
            selectedSlot = selectedSlot,
            modifier = Modifier.align(Alignment.BottomCenter),
            onTabSelected = { slot ->
                when {
                    isOnDetail && hasUnsavedChanges -> pendingNavSlot = slot
                    isOnDetail && !hasUnsavedChanges -> navigateToSlot(slot)
                    else -> {
                        val route = when (slot) {
                            0 -> "home"; 1 -> "complaints"; 3 -> "alerts"; else -> "profile"
                        }
                        innerNav.navigate(route) {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    }
                }
            },
            onFabClick = { showFabSheet = true }
        )

        if (!isFullScreenRoute && showFabSheet) {
            ModalBottomSheet(
                onDismissRequest = { showFabSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        "What would you like to do?",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                    HorizontalDivider()
                    // Report Damage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showFabSheet = false
                                innerNav.navigate("report")
                            }
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(BrandBlue.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(id = R.drawable.plus), contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("Report Damage", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text("Submit a road damage complaint", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                        }
                    }
                    HorizontalDivider()
                    // Start Survey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showFabSheet = false
                                innerNav.navigate("create_course")
                            }
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(BrandBlue.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(id = R.drawable.video), contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("Start Survey", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text("Record a road survey with GPS tracking", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun CitizenBottomNav(
    selectedSlot: Int,
    modifier: Modifier = Modifier,
    onTabSelected: (Int) -> Unit,
    onFabClick: () -> Unit
) {
    // Remap selected slot to a logical index that skips slot 2 for animation
    // Slot: 0→logical 0, 1→logical 1, 3→logical 2, 4→logical 3
    val logicalIndex = when (selectedSlot) {
        0 -> 0; 1 -> 1; 3 -> 2; 4 -> 3; else -> 0
    }
    val animatedLogical by animateFloatAsState(
        targetValue = logicalIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "citizen_bubble"
    )
    // Convert animated logical back to 5-slot float, skipping slot 2.
    // Use 1.5f threshold (midpoint) so spring overshoot from logical 1 doesn't
    // accidentally trigger the +1 jump toward the FAB slot.
    val animatedSlotFloat = if (animatedLogical < 1.5f) animatedLogical else animatedLogical + 1f

    val barColor = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current
    val totalSlots = 5

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT + BUBBLE_RADIUS)
    ) {
        val bubbleRadiusPx = with(density) { BUBBLE_RADIUS.toPx() }
        val itemWidthPx = constraints.maxWidth.toFloat() / totalSlots  // uses BoxWithConstraintsScope.constraints

        val bubbleCenterXPx = itemWidthPx * (animatedSlotFloat + 0.5f)
        val bubbleOffsetXDp = with(density) { (bubbleCenterXPx - bubbleRadiusPx).toDp() }

        val fabCenterXPx = itemWidthPx * 2.5f  // always at slot 2
        val fabOffsetXDp = with(density) { (fabCenterXPx - bubbleRadiusPx).toDp() }

        // Wavy bar background
        Canvas(Modifier.fillMaxSize()) {
            drawWavyBar(
                centerX = bubbleCenterXPx,
                barColor = barColor,
                bubbleRadiusPx = bubbleRadiusPx
            )
        }

        // Animated tab bubble
        Box(
            modifier = Modifier
                .offset(x = bubbleOffsetXDp, y = 0.dp)
                .size(BUBBLE_RADIUS * 2)
                .background(BrandBlue, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val selectedItem = when (selectedSlot) {
                0 -> CITIZEN_TAB_ITEMS[0]
                1 -> CITIZEN_TAB_ITEMS[1]
                3 -> CITIZEN_TAB_ITEMS[2]
                4 -> CITIZEN_TAB_ITEMS[3]
                else -> CITIZEN_TAB_ITEMS[0]
            }
            Icon(
                painter = painterResource(id = selectedItem.iconRes),
                contentDescription = selectedItem.label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        // Fixed FAB at center slot 2
        Box(
            modifier = Modifier
                .offset(x = fabOffsetXDp, y = 0.dp)
                .size(BUBBLE_RADIUS * 2)
                .background(BrandBlue, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onFabClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.plus),
                contentDescription = "Report issue",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        // Bottom row: tap targets for all 5 slots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Slot 0: Home
            CitizenTabItem(
                item = CITIZEN_TAB_ITEMS[0],
                isSelected = selectedSlot == 0,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(0) }
            )
            // Slot 1: Complaints
            CitizenTabItem(
                item = CITIZEN_TAB_ITEMS[1],
                isSelected = selectedSlot == 1,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(1) }
            )
            // Slot 2: FAB touch target
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onFabClick() }
            )
            // Slot 3: Alerts
            CitizenTabItem(
                item = CITIZEN_TAB_ITEMS[2],
                isSelected = selectedSlot == 3,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(3) }
            )
            // Slot 4: Profile
            CitizenTabItem(
                item = CITIZEN_TAB_ITEMS[3],
                isSelected = selectedSlot == 4,
                modifier = Modifier.weight(1f),
                onClick = { onTabSelected(4) }
            )
        }
    }
}

@Composable
private fun CitizenTabItem(
    item: BottomNavItem,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            // Icon lives in the animated bubble above; just show label here
            Text(text = item.label, fontSize = 10.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painter = painterResource(id = item.iconRes),
                    contentDescription = item.label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(text = item.label, fontSize = 10.sp, color = Color.Black)
            }
        }
    }
}

// ─── Staff shell (admin) — 4 wavy tabs ───────────────────────────────────────

@Composable
private fun StaffShell(
    onLogout: () -> Unit,
    userSession: UserSession
) {
    // Instantiate here so loadMapData() fires as soon as the admin shell loads,
    // not lazily when the user first taps the map tab.
    val mapViewModel: AdminMapViewModel = hiltViewModel()

    val innerNav = rememberNavController()
    val backStackEntry by innerNav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val selectedIndex = STAFF_NAV_ITEMS.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    var pendingAdminMapFocus       by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pendingAdminSurveyTrackId  by remember { mutableStateOf<String?>(null) }
    var pendingTypeFilter          by remember { mutableStateOf<String?>(null) }
    var pendingStatusFilter        by remember { mutableStateOf<String?>(null) }
    var adminMapResetKey           by remember { mutableStateOf(0) }
    var adminPrevRoute             by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentRoute) {
        if (currentRoute == "map"
            && adminPrevRoute != null && adminPrevRoute != "map"
            && pendingAdminMapFocus == null && pendingAdminSurveyTrackId == null
        ) {
            adminMapResetKey++
        }
        adminPrevRoute = currentRoute
    }

    fun navTo(route: String) {
        innerNav.navigate(route) {
            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController    = innerNav,
            startDestination = "home",
            modifier         = Modifier
                .fillMaxSize()
                .padding(bottom = BAR_HEIGHT + BUBBLE_RADIUS)
        ) {
            composable("home") {
                AdminDashboardScreen(
                    adminName = userSession.userName,
                    onNavigateToSubmissions = { type, status ->
                        pendingTypeFilter   = type
                        pendingStatusFilter = status
                        innerNav.navigate("submissions") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState    = true
                        }
                    },
                    onNavigateToUsers = {
                        innerNav.navigate("admin_users") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState    = true
                        }
                    },
                    onNavigateToAnalytics = { innerNav.navigate("analytics") },
                    onNavigateToReports   = { innerNav.navigate("reports") }
                )
            }
            composable("map") { Box(Modifier.fillMaxSize()) }
            composable("analytics") {
                AdminAnalyticsScreen(onBack = { innerNav.popBackStack() })
            }
            composable("reports") {
                AdminReportScreen(onBack = { innerNav.popBackStack() })
            }
            composable("submissions") {
                val typeArg   = pendingTypeFilter.also   { pendingTypeFilter   = null }
                val statusArg = pendingStatusFilter.also { pendingStatusFilter = null }
                AdminSubmissionsScreen(
                    initialTypeFilter   = typeArg,
                    initialStatusFilter = statusArg,
                    onViewOnMap = { lat, lng ->
                        pendingAdminMapFocus = lat to lng
                        innerNav.navigate("map") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState    = true
                        }
                    },
                    onViewSurveyOnMap = { surveyId ->
                        pendingAdminSurveyTrackId = surveyId
                        innerNav.navigate("map") {
                            popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState    = true
                        }
                    }
                )
            }
            composable("admin_users") {
                AdminUsersScreen(
                    currentUserEmail = userSession.userEmail,
                    currentUserRole  = userSession.userRole
                )
            }
            composable("settings") {
                ProfileScreen(userSession = userSession, onLogout = onLogout)
            }
        }

        // Always-alive map: keeps the AndroidView in composition so tiles don't reload on every tab switch.
        Box(
            modifier = if (currentRoute == "map")
                Modifier.fillMaxSize().padding(bottom = BAR_HEIGHT + BUBBLE_RADIUS)
            else
                Modifier.size(0.dp)
        ) {
            AdminMapScreen(
                focusPoint        = pendingAdminMapFocus,
                onFocusConsumed   = { pendingAdminMapFocus = null },
                focusSurveyId     = pendingAdminSurveyTrackId,
                onSurveyConsumed  = { pendingAdminSurveyTrackId = null },
                resetKey          = adminMapResetKey,
                viewModel         = mapViewModel
            )
        }

        WavyBottomNav(
            selectedIndex = selectedIndex,
            modifier = Modifier.align(Alignment.BottomCenter),
            onItemSelected = { index ->
                innerNav.navigate(STAFF_NAV_ITEMS[index].route) {
                    popUpTo(innerNav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        )
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun WavyBottomNav(
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onItemSelected: (Int) -> Unit
) {
    val items = STAFF_NAV_ITEMS
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "staff_bubble_pos"
    )

    val barColor = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT + BUBBLE_RADIUS)
    ) {
        val bubbleRadiusPx = with(density) { BUBBLE_RADIUS.toPx() }
        val itemWidthPx = constraints.maxWidth.toFloat() / items.size  // uses BoxWithConstraintsScope.constraints
        val bubbleCenterXPx = itemWidthPx * (animatedIndex + 0.5f)
        val bubbleOffsetXDp = with(density) { (bubbleCenterXPx - bubbleRadiusPx).toDp() }

        Canvas(Modifier.fillMaxSize()) {
            drawWavyBar(
                centerX = bubbleCenterXPx,
                barColor = barColor,
                bubbleRadiusPx = bubbleRadiusPx
            )
        }

        Box(
            modifier = Modifier
                .offset(x = bubbleOffsetXDp, y = 0.dp)
                .size(BUBBLE_RADIUS * 2)
                .background(BrandBlue, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = items[selectedIndex].iconRes),
                contentDescription = items[selectedIndex].label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, item ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onItemSelected(i) },
                    contentAlignment = Alignment.Center
                ) {
                    if (i != selectedIndex) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = item.iconRes),
                                contentDescription = item.label,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                color = Color.Black
                            )
                        }
                    } else {
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            color = Color.Black,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

// ─── Shared canvas drawing ────────────────────────────────────────────────────

private fun DrawScope.drawWavyBar(
    centerX: Float,
    barColor: Color,
    bubbleRadiusPx: Float
) {
    val curveWidth = bubbleRadiusPx * 2.3f
    val curveDepth = bubbleRadiusPx * 0.8f

    val leftCurveEnd = (centerX - curveWidth).coerceAtLeast(0f)
    val rightCurveEnd = (centerX + curveWidth).coerceAtMost(size.width)

    val path = Path()
    path.moveTo(0f, bubbleRadiusPx)
    path.lineTo(leftCurveEnd, bubbleRadiusPx)
    path.cubicTo(
        centerX - curveWidth * 0.5f, bubbleRadiusPx,
        centerX - bubbleRadiusPx * 1.2f, bubbleRadiusPx + curveDepth,
        centerX, bubbleRadiusPx + curveDepth
    )
    path.cubicTo(
        centerX + bubbleRadiusPx * 1.2f, bubbleRadiusPx + curveDepth,
        centerX + curveWidth * 0.5f, bubbleRadiusPx,
        rightCurveEnd, bubbleRadiusPx
    )
    path.lineTo(size.width, bubbleRadiusPx)
    path.lineTo(size.width, size.height)
    path.lineTo(0f, size.height)
    path.close()

    drawPath(path, barColor)
}
