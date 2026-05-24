package com.example.roaddamageapp.ui.citizen.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.roaddamageapp.R
import com.example.roaddamageapp.ui.citizen.map.CitizenMapViewModel.SurveyTrack
import com.example.roaddamageapp.ui.components.CenteredInfoWindow
import com.example.roaddamageapp.data.local.entity.ComplaintEntity
import com.example.roaddamageapp.data.model.SurveyDetectionItem
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.ScaleBarOverlay
import java.io.File

// ── Colors ────────────────────────────────────────────────────────────────────

private val COMPLAINT_COLOR     = 0xFF00838F.toInt()  // teal — distinct from damage severity colors
private val SURVEY_TRACK_COLOR  = 0xFF43A047.toInt()  // green
private val USER_LOCATION_COLOR = 0xFF2196F3.toInt()  // blue

private fun severityColor(severity: String): Int = when (severity.uppercase()) {
    "LOW"      -> 0xFFBC6C25.toInt()
    "MEDIUM"   -> 0xFFDDA15E.toInt()
    "HIGH"     -> 0xFFB5A86A.toInt()
    "CRITICAL" -> 0xFF606C38.toInt()
    else       -> 0xFFDDA15E.toInt()
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitizenMapScreen(
    onBack: (() -> Unit)? = null,
    overrideTitle: String? = null,
    focusPoint: Pair<Double, Double>? = null,
    onFocusConsumed: () -> Unit = {},
    focusSurveyTrackId: Long? = null,
    onSurveyTrackConsumed: () -> Unit = {},
    resetKey: Int = 0,
    viewModel: CitizenMapViewModel = hiltViewModel()
) {
    val context        = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val detections    by viewModel.detections.collectAsStateWithLifecycle()
    val complaints    by viewModel.complaints.collectAsStateWithLifecycle()
    val surveyTracks  by viewModel.surveyTracks.collectAsStateWithLifecycle()
    val userLocation  by viewModel.userLocation.collectAsStateWithLifecycle()

    // Restart location updates when returning from Settings (GPS enabled after launch)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.restartLocationUpdates()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidTileCache = File(context.cacheDir, "osmdroid")
        }
    }

    // Reference to the live MapView so FAB and LaunchedEffects can animate it
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Wait for GPS before revealing the map; time out after 8 s so GPS-denied users still see the map
    var locationTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(8_000)
        locationTimedOut = true
    }

    // Focus on a specific complaint coordinate (zoom in close)
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            mapViewRef?.controller?.animateTo(GeoPoint(focusPoint.first, focusPoint.second))
            mapViewRef?.controller?.setZoom(21.24)
            // Wait for the animation to settle, then open the info window on the matching marker
            kotlinx.coroutines.delay(400)
            mapViewRef?.overlays
                ?.filterIsInstance<Marker>()
                ?.find { it.position.latitude == focusPoint.first && it.position.longitude == focusPoint.second }
                ?.showInfoWindow()
            onFocusConsumed()
        }
    }

    // Zoom to the bounding box of a survey track.
    // Only consume the id once the track data is actually available — if surveyTracks
    // is still loading the effect will re-fire when the list updates.
    LaunchedEffect(focusSurveyTrackId, surveyTracks) {
        if (focusSurveyTrackId != null && surveyTracks.isNotEmpty()) {
            val track = surveyTracks.find { it.courseId == focusSurveyTrackId }
            val points = track
                ?.points
                ?.filter { it.first != 0.0 || it.second != 0.0 }
                ?.map { GeoPoint(it.first, it.second) }
            if (!points.isNullOrEmpty()) {
                val north = points.maxOf { it.latitude }
                val south = points.minOf { it.latitude }
                val east  = points.maxOf { it.longitude }
                val west  = points.minOf { it.longitude }
                mapViewRef?.zoomToBoundingBox(BoundingBox(north, east, south, west), true, 120)
                // Wait for zoom animation, then open the info window on the matching polyline
                kotlinx.coroutines.delay(400)
                val midPoint = GeoPoint((north + south) / 2, (east + west) / 2)
                val matchingPolyline = mapViewRef?.overlays
                    ?.filterIsInstance<Polyline>()
                    ?.find { it.title == track.courseName }
                matchingPolyline?.infoWindow?.open(matchingPolyline, midPoint, 0, 0)
                onSurveyTrackConsumed()
            }
            // If track not found yet (data still loading), don't consume — wait for next emission
        }
    }

    // Reset map to default center/zoom when the user returns to Home without a pending focus
    LaunchedEffect(resetKey) {
        if (resetKey == 0) return@LaunchedEffect
        val center = userLocation
            ?: complaints.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }
                ?.let { it.latitude to it.longitude }
            ?: surveyTracks.firstOrNull { it.points.isNotEmpty() }?.points?.firstOrNull()
            ?: (28.6139 to 77.2090)
        mapViewRef?.controller?.animateTo(GeoPoint(center.first, center.second))
        mapViewRef?.controller?.setZoom(20.23)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(overrideTitle ?: if (onBack == null) "Home" else "Damage Map", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (onBack != null) {
                        TextButton(onClick = onBack) { Text("Back") }
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.refresh() }) { Text("Refresh") }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {

            val locationReady = userLocation != null || locationTimedOut

            if (!locationReady) {
                val composition by rememberLottieComposition(LottieCompositionSpec.Asset("Loading_Animation.json"))
                val progress by animateLottieCompositionAsState(composition, iterations = LottieConstants.IterateForever)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LottieAnimation(composition, { progress }, modifier = Modifier.size(170.dp))
                }
            } else {
                // Default center: user location first, then first complaint/survey, then Delhi
                val defaultCenter = userLocation
                    ?: complaints.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }
                        ?.let { it.latitude to it.longitude }
                    ?: surveyTracks.firstOrNull { it.points.isNotEmpty() }
                        ?.points?.firstOrNull()
                    ?: (28.6139 to 77.2090) // fallback: New Delhi

                OsmDroidMap(
                    modifier        = Modifier.fillMaxSize(),
                    defaultCenter   = defaultCenter,
                    detections      = detections,
                    complaints      = complaints,
                    surveyTracks    = surveyTracks,
                    userLocation    = userLocation,
                    onMapReady      = { mapViewRef = it }
                )
            }

            // My Location FAB
            FloatingActionButton(
                onClick = {
                    userLocation?.let { (lat, lng) ->
                        mapViewRef?.controller?.animateTo(GeoPoint(lat, lng))
                        mapViewRef?.controller?.setZoom(21.24)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 80.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = Color(USER_LOCATION_COLOR)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "My Location")
            }

            // Legend
            MapLegend(modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 80.dp))
        }
    }
}

@Composable
private fun OsmDroidMap(
    modifier: Modifier,
    defaultCenter: Pair<Double, Double>,
    detections: List<SurveyDetectionItem>,
    complaints: List<ComplaintEntity>,
    surveyTracks: List<SurveyTrack>,
    userLocation: Pair<Double, Double>?,
    onMapReady: (MapView) -> Unit
) {
    val context = LocalContext.current
    val scaleBarRef = remember { mutableStateOf<ScaleBarOverlay?>(null) }

    AndroidView(
        modifier = modifier,
        factory  = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(20.23)
                controller.setCenter(GeoPoint(defaultCenter.first, defaultCenter.second))
                val density = ctx.resources.displayMetrics.density
                val offsetPx = (16 * density).toInt()
                val scaleBar = ScaleBarOverlay(this).apply {
                    setCentred(false)
                    setAlignBottom(false)
                    setScaleBarOffset(offsetPx, offsetPx)
                }
                scaleBarRef.value = scaleBar
                overlays.add(scaleBar)
                onMapReady(this)
            }
        },
        update = { mapView ->
            mapView.overlays.clear()
            // Re-add scale bar first so it renders below markers
            scaleBarRef.value?.let { mapView.overlays.add(it) }

            // Survey tracks — green dashed polylines
            surveyTracks.forEach { track ->
                val geoPoints = track.points
                    .filter { it.first != 0.0 || it.second != 0.0 }
                    .map { GeoPoint(it.first, it.second) }
                if (geoPoints.size >= 2) {
                    val polyline = Polyline(mapView).apply {
                        setPoints(geoPoints)
                        title                    = track.courseName
                        infoWindow               = CenteredInfoWindow(mapView)
                        outlinePaint.color       = SURVEY_TRACK_COLOR
                        outlinePaint.strokeWidth = 6f
                        outlinePaint.pathEffect  = DashPathEffect(floatArrayOf(18f, 10f), 0f)
                    }
                    mapView.overlays.add(polyline)
                }
            }

            // Damage detection markers — severity-colored dots from survey results
            detections
                .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                .forEach { d ->
                    val sev = d.severity ?: "MEDIUM"
                    val marker = Marker(mapView).apply {
                        position   = GeoPoint(d.latitude, d.longitude)
                        title      = d.damageType
                        snippet    = "$sev · ${"%.0f".format(d.confidence * 100)}%"
                        infoWindow = CenteredInfoWindow(mapView)
                        icon       = circleDrawable(context, severityColor(sev), 12)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    mapView.overlays.add(marker)
                }

            // Complaint markers — orange dots
            complaints
                .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                .forEach { c ->
                    val marker = Marker(mapView).apply {
                        position   = GeoPoint(c.latitude, c.longitude)
                        title      = c.title
                        infoWindow = CenteredInfoWindow(mapView)
                        icon       = circleDrawable(context, COMPLAINT_COLOR, 16)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    mapView.overlays.add(marker)
                }

            // User location — orange dot (drawn last so it's on top)
            userLocation?.let { (lat, lng) ->
                val marker = Marker(mapView).apply {
                    position   = GeoPoint(lat, lng)
                    title      = "You are here"
                    infoWindow = CenteredInfoWindow(mapView)
                    icon       = circleDrawable(context, USER_LOCATION_COLOR, 14)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                mapView.overlays.add(marker)
            }

            mapView.invalidate()
        }
    )
}

@Composable
private fun MapLegend(modifier: Modifier = Modifier) {
    Card(
        modifier  = modifier,
        elevation = CardDefaults.cardElevation(4.dp),
        shape     = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LegendRow(indicator = { ComplaintDot() }, label = "Complaint")
            LegendRow(indicator = { SurveyLine() },  label = "Survey Track")
            LegendRow(indicator = { UserDot() },     label = "Your Location")
            LegendRow(indicator = { Box(Modifier.size(10.dp).background(Color(0xFFBC6C25), CircleShape)) }, label = "Damage: Low")
            LegendRow(indicator = { Box(Modifier.size(10.dp).background(Color(0xFFDDA15E), CircleShape)) }, label = "Damage: Medium")
            LegendRow(indicator = { Box(Modifier.size(10.dp).background(Color(0xFFB5A86A), CircleShape)) }, label = "Damage: High")
            LegendRow(indicator = { Box(Modifier.size(10.dp).background(Color(0xFF606C38), CircleShape)) }, label = "Damage: Critical")
        }
    }
}

@Composable
private fun LegendRow(indicator: @Composable () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        indicator()
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp)
    }
}

@Composable
private fun ComplaintDot() {
    Box(modifier = Modifier
        .size(12.dp)
        .background(Color(0xFF00838F), CircleShape))
}

@Composable
private fun SurveyLine() {
    // Dashed green line indicator
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        repeat(3) {
            Box(modifier = Modifier
                .size(width = 5.dp, height = 3.dp)
                .background(Color(0xFF43A047), RoundedCornerShape(1.dp)))
        }
    }
}

@Composable
private fun UserDot() {
    Box(modifier = Modifier
        .size(12.dp)
        .background(Color(0xFF2196F3), CircleShape))
}


private fun circleDrawable(context: android.content.Context, color: Int, sizeDp: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size    = (sizeDp * density).toInt().coerceAtLeast(1)
    val bitmap  = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas  = Canvas(bitmap)
    val fill    = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    val stroke  = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color  = 0xFFFFFFFF.toInt()
        style       = Paint.Style.STROKE
        strokeWidth = (2 * density)
    }
    val r = size / 2f
    canvas.drawCircle(r, r, r - stroke.strokeWidth, fill)
    canvas.drawCircle(r, r, r - stroke.strokeWidth, stroke)
    return BitmapDrawable(context.resources, bitmap)
}
