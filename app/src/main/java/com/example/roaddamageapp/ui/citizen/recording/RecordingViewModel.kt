package com.example.roaddamageapp.ui.citizen.recording

import android.content.Context
import android.content.Intent
import androidx.camera.core.Preview
import androidx.lifecycle.ViewModel
import com.example.roaddamageapp.service.RecordingService
import com.example.roaddamageapp.service.RecordingStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class RecordingViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val stateHolder: RecordingStateHolder
) : ViewModel() {

    val recordingInfo: StateFlow<RecordingStateHolder.RecordingInfo> = stateHolder.info

    fun startRecording(courseId: Long, chunkDurationSeconds: Int = 120) {
        val intent = Intent(context, RecordingService::class.java).apply {
            action = RecordingService.ACTION_START
            putExtra(RecordingService.EXTRA_COURSE_ID, courseId)
            putExtra(RecordingService.EXTRA_CHUNK_DURATION, chunkDurationSeconds)
        }
        context.startForegroundService(intent)
    }

    fun stopRecording() {
        val intent = Intent(context, RecordingService::class.java).apply {
            action = RecordingService.ACTION_STOP
        }
        context.startService(intent)
    }

    /** Formats seconds into mm:ss string */
    fun formatTime(totalSeconds: Int): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%02d:%02d".format(m, s)
    }

    /** Formats metres into a human-readable string */
    fun formatDistance(metres: Float): String = when {
        metres < 1000f -> "%.0f m".format(metres)
        else           -> "%.2f km".format(metres / 1000f)
    }

    /** Called by the UI to connect or disconnect the camera preview surface. */
    fun setPreviewSurfaceProvider(provider: Preview.SurfaceProvider?) {
        stateHolder.setPreviewSurfaceProvider(provider)
    }
}
