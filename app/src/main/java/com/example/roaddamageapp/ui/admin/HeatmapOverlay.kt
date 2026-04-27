package com.example.roaddamageapp.ui.admin

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.roaddamageapp.data.model.AdminDetectionItem
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.sqrt

class HeatmapOverlay(private val detections: List<AdminDetectionItem>) : Overlay() {

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || detections.isEmpty()) return

        val projection = mapView.projection
        val metersPerPixel = projection.metersToEquatorPixels(1f)
        val radiusPx = (50.0 / metersPerPixel).toFloat().coerceIn(20f, 200f)

        val screenPoint = android.graphics.Point()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }

        detections
            .filter { it.latitude != 0.0 || it.longitude != 0.0 }
            .forEach { d ->
                projection.toPixels(GeoPoint(d.latitude, d.longitude), screenPoint)
                val weight = sqrt(d.eventCount.toDouble()).coerceIn(1.0, 10.0).toFloat()
                val scaledRadius = radiusPx * (0.5f + weight / 10f)

                val edgeColor = when (d.severity.uppercase()) {
                    "CRITICAL" -> 0x969C27B0.toInt()
                    "HIGH"     -> 0x96F44336.toInt()
                    "MEDIUM"   -> 0x96FF9800.toInt()
                    else       -> 0x964CAF50.toInt()
                }

                paint.shader = RadialGradient(
                    screenPoint.x.toFloat(),
                    screenPoint.y.toFloat(),
                    scaledRadius,
                    intArrayOf(edgeColor, 0x00000000),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(
                    screenPoint.x.toFloat(),
                    screenPoint.y.toFloat(),
                    scaledRadius,
                    paint
                )
            }
    }
}
