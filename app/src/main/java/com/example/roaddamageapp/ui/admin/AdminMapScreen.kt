package com.example.roaddamageapp.ui.admin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.roaddamageapp.R
import com.example.roaddamageapp.data.model.AdminComplaintResponse
import com.example.roaddamageapp.data.model.AdminDetectionItem
import com.example.roaddamageapp.data.model.AdminGpsTrackResponse
import com.example.roaddamageapp.ui.components.CenteredInfoWindow
import com.example.roaddamageapp.ui.components.FullScreenLoading
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.ScaleBarOverlay
import java.io.File

private val COMPLAINT_COLOR     = 0xFF00838F.toInt()  // teal — distinct from damage severity colors
private val SURVEY_TRACK_COLOR  = 0xFF43A047.toInt()
private val USER_LOCATION_COLOR = 0xFF2196F3.toInt()

private fun severityColor(severity: String): Int = when (severity.uppercase()) {
    "LOW"      -> 0xFFBC6C25.toInt()
    "MEDIUM"   -> 0xFFDDA15E.toInt()
    "HIGH"     -> 0xFFB5A86A.toInt()
    "CRITICAL" -> 0xFF606C38.toInt()
    else       -> 0xFFDDA15E.toInt()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMapScreen(
    focusPoint: Pair<Double, Double>? = null,
    onFocusConsumed: () -> Unit = {},
    focusSurveyId: String? = null,
    onSurveyConsumed: () -> Unit = {},
    resetKey: Int = 0,
    viewModel: AdminMapViewModel = hiltViewModel()
) {
    val context      = LocalContext.current
    val state        by viewModel.state.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidTileCache = File(context.cacheDir, "osmdroid")
        }
    }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var heatmapEnabled by remember { mutableStateOf(false) }

    // Wait for GPS before revealing the map; time out after 8 s so GPS-denied users still see the map
    var locationTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(8_000)
        locationTimedOut = true
    }

    // Focus on a complaint coordinate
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

    // Zoom to a survey track bounding box
    LaunchedEffect(focusSurveyId, state.surveyTracks) {
        if (focusSurveyId != null) {
            val track = state.surveyTracks.find { it.surveyId == focusSurveyId }
            val points = track
                ?.points
                ?.filter { it.lat != 0.0 || it.lng != 0.0 }
                ?.map { GeoPoint(it.lat, it.lng) }
            if (!points.isNullOrEmpty()) {
                val north = points.maxOf { it.latitude }
                val south = points.minOf { it.latitude }
                val east  = points.maxOf { it.longitude }
                val west  = points.minOf { it.longitude }
                mapViewRef?.zoomToBoundingBox(
                    org.osmdroid.util.BoundingBox(north, east, south, west), true, 120
                )
                // Wait for zoom animation, then open the info window on the matching polyline
                kotlinx.coroutines.delay(400)
                val midPoint = GeoPoint((north + south) / 2, (east + west) / 2)
                val matchingPolyline = mapViewRef?.overlays
                    ?.filterIsInstance<Polyline>()
                    ?.find { it.title == track.title }
                matchingPolyline?.infoWindow?.open(matchingPolyline, midPoint, 0, 0)
            }
            onSurveyConsumed()
        }
    }

    // Reset map to default center/zoom when the user returns to the Map tab without a pending focus
    LaunchedEffect(resetKey) {
        if (resetKey == 0) return@LaunchedEffect
        val center = userLocation
            ?: state.complaints.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }
                ?.let { it.latitude to it.longitude }
            ?: state.surveyTracks.firstOrNull { it.points.isNotEmpty() }
                ?.points?.firstOrNull()?.let { it.lat to it.lng }
            ?: (28.6139 to 77.2090)
        mapViewRef?.controller?.animateTo(GeoPoint(center.first, center.second))
        mapViewRef?.controller?.setZoom(20.23)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title   = { Text("Map", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconToggleButton(
                        checked = heatmapEnabled,
                        onCheckedChange = { heatmapEnabled = it }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_heatmap),
                            contentDescription = "Toggle Heatmap",
                            tint = if (heatmapEnabled)
                                MaterialTheme.colorScheme.primary
                            else
                                LocalContentColor.current
                        )
                    }
                    IconButton(onClick = { viewModel.loadMapData(force = true) }) {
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
            val locationReady = userLocation != null || locationTimedOut

            if (!locationReady || (state.loading && state.complaints.isEmpty() && state.surveyTracks.isEmpty())) {
                FullScreenLoading()
            } else {
                val defaultCenter = userLocation
                    ?: state.complaints.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }
                        ?.let { it.latitude to it.longitude }
                    ?: state.surveyTracks.firstOrNull { it.points.isNotEmpty() }
                        ?.points?.firstOrNull()
                        ?.let { it.lat to it.lng }
                    ?: (28.6139 to 77.2090)

                AdminOsmMap(
                    modifier       = Modifier.fillMaxSize(),
                    defaultCenter  = defaultCenter,
                    complaints     = state.complaints,
                    surveyTracks   = state.surveyTracks,
                    detections     = state.detections,
                    userLocation   = userLocation,
                    heatmapEnabled = heatmapEnabled,
                    onMapReady     = { mapViewRef = it }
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
                modifier       = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 80.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor   = Color(USER_LOCATION_COLOR)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "My Location")
            }

            // Legend
            AdminMapLegend(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 80.dp)
            )

            // Error snackbar
            if (state.error != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    color  = MaterialTheme.colorScheme.errorContainer,
                    shape  = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        state.error!!,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style    = MaterialTheme.typography.bodySmall,
                        color    = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminOsmMap(
    modifier: Modifier,
    defaultCenter: Pair<Double, Double>,
    complaints: List<AdminComplaintResponse>,
    surveyTracks: List<AdminGpsTrackResponse>,
    detections: List<AdminDetectionItem>,
    userLocation: Pair<Double, Double>?,
    heatmapEnabled: Boolean,
    onMapReady: (MapView) -> Unit
) {
    val context     = LocalContext.current
    val scaleBarRef = remember { mutableStateOf<ScaleBarOverlay?>(null) }

    AndroidView(
        modifier = modifier,
        factory  = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(20.23)
                controller.setCenter(GeoPoint(defaultCenter.first, defaultCenter.second))
                val density  = ctx.resources.displayMetrics.density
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
            scaleBarRef.value?.let { mapView.overlays.add(it) }

            // Survey tracks — green dashed polylines
            surveyTracks.forEach { track ->
                val geoPoints = track.points
                    .filter { it.lat != 0.0 || it.lng != 0.0 }
                    .map { GeoPoint(it.lat, it.lng) }
                if (geoPoints.size >= 2) {
                    val polyline = Polyline(mapView).apply {
                        setPoints(geoPoints)
                        title                    = track.title
                        infoWindow               = CenteredInfoWindow(mapView)
                        outlinePaint.color       = SURVEY_TRACK_COLOR
                        outlinePaint.strokeWidth = 6f
                        outlinePaint.pathEffect  = DashPathEffect(floatArrayOf(18f, 10f), 0f)
                    }
                    mapView.overlays.add(polyline)
                }
            }

            if (heatmapEnabled) {
                // Heatmap mode — RadialGradient density overlay, no individual detection markers
                mapView.overlays.add(HeatmapOverlay(detections))
            } else {
                // Damage detection markers — severity-colored dots on the survey track
                detections
                    .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                    .forEach { d ->
                        val marker = Marker(mapView).apply {
                            position   = GeoPoint(d.latitude, d.longitude)
                            title      = d.damageType
                            snippet    = "${d.severity} · ${d.eventCount} reports · ${"%.0f".format(d.confidence * 100)}%"
                            infoWindow = CenteredInfoWindow(mapView)
                            icon       = adminCircleDrawable(context, severityColor(d.severity), 12)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        }
                        mapView.overlays.add(marker)
                    }
            }

            // Complaint markers — orange dots
            complaints
                .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                .forEach { c ->
                    val marker = Marker(mapView).apply {
                        position   = GeoPoint(c.latitude, c.longitude)
                        title      = c.title
                        snippet    = c.damageType
                        infoWindow = CenteredInfoWindow(mapView)
                        icon       = adminCircleDrawable(context, COMPLAINT_COLOR, 16)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                    mapView.overlays.add(marker)
                }

            // User location — blue dot (on top)
            userLocation?.let { (lat, lng) ->
                val marker = Marker(mapView).apply {
                    position   = GeoPoint(lat, lng)
                    title      = "You are here"
                    infoWindow = CenteredInfoWindow(mapView)
                    icon       = adminCircleDrawable(context, USER_LOCATION_COLOR, 14)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                mapView.overlays.add(marker)
            }

            mapView.invalidate()
        }
    )
}

@Composable
private fun AdminMapLegend(modifier: Modifier = Modifier) {
    Card(
        modifier  = modifier,
        elevation = CardDefaults.cardElevation(4.dp),
        shape     = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier            = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(12.dp).background(Color(0xFF00838F), CircleShape)) },
                label = "Complaint"
            )
            AdminLegendRow(
                indicator = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(3) {
                            Box(modifier = Modifier.size(width = 5.dp, height = 3.dp).background(Color(0xFF43A047), RoundedCornerShape(1.dp)))
                        }
                    }
                },
                label = "Survey Track"
            )
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(12.dp).background(Color(0xFF2196F3), CircleShape)) },
                label = "Your Location"
            )
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(10.dp).background(Color(0xFFBC6C25), CircleShape)) },
                label = "Damage: Low"
            )
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(10.dp).background(Color(0xFFDDA15E), CircleShape)) },
                label = "Damage: Medium"
            )
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(10.dp).background(Color(0xFFB5A86A), CircleShape)) },
                label = "Damage: High"
            )
            AdminLegendRow(
                indicator = { Box(modifier = Modifier.size(10.dp).background(Color(0xFF606C38), CircleShape)) },
                label = "Damage: Critical"
            )
        }
    }
}

@Composable
private fun AdminLegendRow(indicator: @Composable () -> Unit, label: String) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        indicator()
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp)
    }
}

private fun adminCircleDrawable(context: android.content.Context, color: Int, sizeDp: Int): BitmapDrawable {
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
