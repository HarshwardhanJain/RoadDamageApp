package com.example.roaddamageapp.ui.components

import android.os.Handler
import android.os.Looper
import android.widget.TextView
import com.example.roaddamageapp.R
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.infowindow.InfoWindow

class CenteredInfoWindow(mapView: MapView) : InfoWindow(R.layout.map_bubble, mapView) {

    private val handler = Handler(Looper.getMainLooper())
    private val dismissRunnable = Runnable { close() }

    override fun onOpen(item: Any?) {
        val title = when (item) {
            is Marker   -> item.title
            is Polyline -> item.title
            else        -> null
        }
        mView.findViewById<TextView>(R.id.bubble_title)?.text = title ?: ""
        mView.setOnClickListener { close() }

        handler.removeCallbacks(dismissRunnable)
        handler.postDelayed(dismissRunnable, 3_000)
    }

    override fun onClose() {
        handler.removeCallbacks(dismissRunnable)
    }
}
