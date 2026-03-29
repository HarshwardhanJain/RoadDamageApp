package com.example.roaddamageapp.service

import androidx.camera.core.Preview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingStateHolder @Inject constructor() {

    enum class Status { IDLE, RECORDING, STOPPING }

    data class RecordingInfo(
        val status: Status = Status.IDLE,
        val courseId: Long = -1L,
        val chunkNumber: Int = 0,
        val chunkElapsedSeconds: Int = 0,
        val totalElapsedSeconds: Int = 0,
        val distanceMetres: Float = 0f,
        val timeOfDay: String = "DAY",
        val gpsAcquired: Boolean = false,
        val error: String? = null
    )

    private val _info = MutableStateFlow(RecordingInfo())
    val info: StateFlow<RecordingInfo> = _info.asStateFlow()

    fun update(block: RecordingInfo.() -> RecordingInfo) = _info.update(block)
    fun reset() = _info.update { RecordingInfo() }

    // ── Camera preview surface hook ───────────────────────────────────────────
    // The UI sets a SurfaceProvider when it wants to show the preview,
    // and clears it (null) when preview is hidden or screen is left.
    private val _previewSurfaceProvider = MutableStateFlow<Preview.SurfaceProvider?>(null)
    val previewSurfaceProvider: StateFlow<Preview.SurfaceProvider?> = _previewSurfaceProvider.asStateFlow()

    fun setPreviewSurfaceProvider(provider: Preview.SurfaceProvider?) {
        _previewSurfaceProvider.value = provider
    }
}
