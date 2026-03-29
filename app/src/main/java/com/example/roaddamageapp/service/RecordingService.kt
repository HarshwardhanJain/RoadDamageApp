package com.example.roaddamageapp.service

import android.app.PendingIntent
import android.content.Intent
import android.location.Location
import android.os.PowerManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.roaddamageapp.MainActivity
import com.example.roaddamageapp.RoadDamageApp.Companion.RECORDING_CHANNEL_ID
import com.example.roaddamageapp.data.local.dao.CourseDao
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.dao.VideoChunkDao
import com.example.roaddamageapp.data.local.entity.CourseEntity
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import com.example.roaddamageapp.worker.UploadScheduler
import com.example.roaddamageapp.data.location.GpsTrackWriter
import com.example.roaddamageapp.data.location.LocationTracker
import com.example.roaddamageapp.util.FileHelper
import com.example.roaddamageapp.util.TimeHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class RecordingService : LifecycleService() {

    companion object {
        const val ACTION_START = "com.example.roaddamageapp.START_RECORDING"
        const val ACTION_STOP  = "com.example.roaddamageapp.STOP_RECORDING"
        const val EXTRA_COURSE_ID       = "extra_course_id"
        const val EXTRA_CHUNK_DURATION  = "extra_chunk_duration"
        private const val NOTIFICATION_ID = 1001
    }

    @Inject lateinit var courseDao: CourseDao
    @Inject lateinit var videoChunkDao: VideoChunkDao
    @Inject lateinit var uploadQueueDao: UploadQueueDao
    @Inject lateinit var locationTracker: LocationTracker
    @Inject lateinit var gpsTrackWriter: GpsTrackWriter
    @Inject lateinit var stateHolder: RecordingStateHolder
    @Inject lateinit var uploadScheduler: UploadScheduler

    private var courseId: Long = -1L
    private var chunkDurationSeconds: Int = 120

    private var processCameraProvider: ProcessCameraProvider? = null
    private var activeRecording: Recording? = null
    private var finalizeDeferred: CompletableDeferred<VideoRecordEvent.Finalize?>? = null
    private var currentPreview: Preview? = null

    private var currentChunkId: Long = -1L
    private var currentGpsFile: File? = null

    private var chunkTimerJob: Job? = null
    private var gpsJob: Job? = null
    private var timerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "RoadDamageApp:RecordingWakeLock"
        ).also { it.acquire(6 * 60 * 60 * 1000L) } // 6-hour safety cap

        // Observe surface provider changes from the UI and apply to the current Preview use case.
        // This handles both the initial show and any show/hide toggles during recording.
        lifecycleScope.launch {
            stateHolder.previewSurfaceProvider.collect { provider ->
                currentPreview?.setSurfaceProvider(provider)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                courseId = intent.getLongExtra(EXTRA_COURSE_ID, -1L)
                chunkDurationSeconds = intent.getIntExtra(EXTRA_CHUNK_DURATION, 120)
                showForegroundNotification()
                initCameraProvider()
                startGlobalTimer()
            }
            ACTION_STOP -> lifecycleScope.launch { stopAllRecording() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        chunkTimerJob?.cancel()
        gpsJob?.cancel()
        timerJob?.cancel()
        wakeLock?.release()
        processCameraProvider?.unbindAll()
        stateHolder.setPreviewSurfaceProvider(null)
        stateHolder.reset()
        super.onDestroy()
    }

    // ── Notification ─────────────────────────────────────────────────────────

    private fun showForegroundNotification() {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, RecordingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, RECORDING_CHANNEL_ID)
            .setContentTitle("Recording Survey")
            .setContentText("Road survey in progress — tap to open")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    // ── Camera Init ───────────────────────────────────────────────────────────

    private fun initCameraProvider() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                processCameraProvider = future.get()
                lifecycleScope.launch { startNewChunk() }
            } catch (e: Exception) {
                android.util.Log.e("RecordingService", "CameraProvider init failed: ${e.message}", e)
                stateHolder.update { copy(error = "Camera unavailable: ${e.message}") }
                stopSelf()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // ── Chunk Logic ───────────────────────────────────────────────────────────

    /** Creates a "Quick Survey" course if none was selected (courseId <= 0). */
    private suspend fun ensureCourse() {
        if (courseId > 0L) return
        val label = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        courseId = courseDao.insert(
            CourseEntity(name = "Quick Survey $label", createdByUserId = "local")
        )
    }

    private suspend fun startNewChunk() {
        ensureCourse()
        val timeOfDay = TimeHelper.getTimeOfDay()
        val videoFile = FileHelper.newVideoChunkFile(this, courseId, timeOfDay)
        val gpsFile   = FileHelper.gpsFileFor(videoFile)

        val chunkId = videoChunkDao.insert(
            VideoChunkEntity(
                courseId        = courseId,
                localFilePath   = videoFile.absolutePath,
                gpsFilePath     = gpsFile.absolutePath,
                durationSeconds = chunkDurationSeconds,
                timeOfDay       = timeOfDay
            )
        )
        currentChunkId = chunkId
        currentGpsFile = gpsFile

        withContext(Dispatchers.Main) { bindAndStartRecording(videoFile) }

        startGpsCollection(chunkId)
        scheduleChunkRotation()

        stateHolder.update {
            copy(
                status              = RecordingStateHolder.Status.RECORDING,
                courseId            = this@RecordingService.courseId,
                chunkNumber         = chunkNumber + 1,
                chunkElapsedSeconds = 0,
                timeOfDay           = timeOfDay
            )
        }
    }

    private fun bindAndStartRecording(videoFile: File) {
        val provider = processCameraProvider ?: return
        try {
            provider.unbindAll()

            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HD))
                .build()
            val videoCapture = VideoCapture.withOutput(recorder)

            // Create a Preview use case so the UI can connect a PreviewView at any time.
            // Apply the current surface provider immediately; the onCreate observer handles future changes.
            val preview = Preview.Builder().build().also { p ->
                currentPreview = p
                p.setSurfaceProvider(stateHolder.previewSurfaceProvider.value)
            }

            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, videoCapture, preview)

            finalizeDeferred = CompletableDeferred<VideoRecordEvent.Finalize?>()
            activeRecording = videoCapture.output
                .prepareRecording(this, FileOutputOptions.Builder(videoFile).build())
                .start(ContextCompat.getMainExecutor(this)) { event: VideoRecordEvent ->
                    if (event is VideoRecordEvent.Finalize) finalizeDeferred?.complete(event)
                }
            android.util.Log.d("RecordingService", "Recording started: ${videoFile.name}")
        } catch (e: Exception) {
            android.util.Log.e("RecordingService", "bindAndStartRecording failed: ${e.message}", e)
            stateHolder.update { copy(error = "Recording failed: ${e.message}") }
            finalizeDeferred?.complete(null)
        }
    }

    private suspend fun rotateChunk() {
        gpsJob?.cancel()
        activeRecording?.stop()
        val event = finalizeDeferred?.await()
        finalizeCurrentChunk(event)
        startNewChunk()
    }

    private suspend fun stopAllRecording() {
        chunkTimerJob?.cancel()
        gpsJob?.cancel()
        stateHolder.update { copy(status = RecordingStateHolder.Status.STOPPING) }

        activeRecording?.stop()
        val event = finalizeDeferred?.await()
        finalizeCurrentChunk(event)

        processCameraProvider?.unbindAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun finalizeCurrentChunk(event: VideoRecordEvent.Finalize?) {
        val chunkId = currentChunkId
        val gpsFile = currentGpsFile ?: return

        gpsTrackWriter.flushToFile(chunkId, gpsFile)
        videoChunkDao.updateUploadStatus(chunkId, "PENDING")
        uploadScheduler.scheduleChunkUpload(chunkId, wifiOnly = false)
    }

    // ── GPS ───────────────────────────────────────────────────────────────────

    private fun startGpsCollection(chunkId: Long) {
        gpsJob?.cancel()
        var lastLat = Double.NaN
        var lastLng = Double.NaN

        gpsJob = lifecycleScope.launch {
            locationTracker.locationUpdates(1_000L).collect { location ->
                gpsTrackWriter.record(chunkId, location)
                stateHolder.update { copy(gpsAcquired = true) }

                if (!lastLat.isNaN()) {
                    val dist = FloatArray(1)
                    Location.distanceBetween(lastLat, lastLng, location.latitude, location.longitude, dist)
                    // Only count as movement if > 3 metres to filter out GPS noise while stationary
                    if (dist[0] > 3f) {
                        stateHolder.update { copy(distanceMetres = distanceMetres + dist[0]) }
                        lastLat = location.latitude
                        lastLng = location.longitude
                    }
                } else {
                    lastLat = location.latitude
                    lastLng = location.longitude
                }
            }
        }
    }

    // ── Timers ────────────────────────────────────────────────────────────────

    private fun scheduleChunkRotation() {
        chunkTimerJob?.cancel()
        chunkTimerJob = lifecycleScope.launch {
            delay(chunkDurationSeconds * 1_000L)
            if (stateHolder.info.value.status == RecordingStateHolder.Status.RECORDING) {
                rotateChunk()
            }
        }
    }

    private fun startGlobalTimer() {
        timerJob = lifecycleScope.launch {
            while (isActive) {
                delay(1_000L)
                stateHolder.update {
                    copy(
                        totalElapsedSeconds = totalElapsedSeconds + 1,
                        chunkElapsedSeconds = chunkElapsedSeconds + 1
                    )
                }
            }
        }
    }
}
