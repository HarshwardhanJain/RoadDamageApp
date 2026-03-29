package com.example.roaddamageapp.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.dao.VideoChunkDao
import com.example.roaddamageapp.data.remote.ApiService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

@HiltWorker
class ChunkUploadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val apiService: ApiService,
    private val videoChunkDao: VideoChunkDao,
    private val uploadQueueDao: UploadQueueDao
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_QUEUE_ID = "queue_id"
        private val VIDEO_MEDIA = "video/mp4".toMediaType()
        private val JSON_MEDIA  = "application/json".toMediaType()
        private val TEXT_MEDIA  = "text/plain".toMediaType()
    }

    override suspend fun doWork(): Result {
        val queueId = inputData.getLong(KEY_QUEUE_ID, -1L)
        if (queueId < 0) return Result.failure()

        val queueEntry = uploadQueueDao.getById(queueId) ?: return Result.failure()
        val chunk = videoChunkDao.getById(queueEntry.itemId) ?: return Result.failure()

        // Mark in-progress
        uploadQueueDao.updateStatus(queueId, "IN_PROGRESS", id.toString())
        videoChunkDao.updateUploadStatus(chunk.id, "UPLOADING")

        return try {
            val videoFile = File(chunk.localFilePath)
            val gpsFile   = File(chunk.gpsFilePath)

            if (!videoFile.exists()) {
                markFailed(queueId, chunk.id, "Video file missing: ${chunk.localFilePath}")
                return Result.failure()
            }

            val videoPart = MultipartBody.Part.createFormData(
                "video", videoFile.name, videoFile.asRequestBody(VIDEO_MEDIA)
            )
            val gpsPart = MultipartBody.Part.createFormData(
                "gps", gpsFile.name,
                if (gpsFile.exists()) gpsFile.asRequestBody(JSON_MEDIA)
                else "[]".toRequestBody(JSON_MEDIA)
            )

            val response = apiService.uploadChunk(
                video           = videoPart,
                gps             = gpsPart,
                courseId        = chunk.courseId.toString().toRequestBody(TEXT_MEDIA),
                timeOfDay       = chunk.timeOfDay.toRequestBody(TEXT_MEDIA),
                recordedAt      = chunk.recordedAt.toString().toRequestBody(TEXT_MEDIA),
                durationSeconds = chunk.durationSeconds.toString().toRequestBody(TEXT_MEDIA)
            )

            // Success — update DB and clean up queue
            videoChunkDao.markUploaded(chunk.id, serverChunkId = response.chunkId)
            uploadQueueDao.updateStatus(queueId, "DONE", id.toString())

            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("ChunkUploadWorker", "Upload failed for chunk ${chunk.id}: ${e.message}", e)

            if (runAttemptCount >= 3) {
                markFailed(queueId, chunk.id, e.message)
                Result.failure()
            } else {
                uploadQueueDao.updateStatus(queueId, "QUEUED")
                videoChunkDao.updateUploadStatus(chunk.id, "PENDING")
                Result.retry()
            }
        }
    }

    private suspend fun markFailed(queueId: Long, chunkId: Long, error: String?) {
        uploadQueueDao.markFailed(queueId, System.currentTimeMillis(), error)
        videoChunkDao.incrementRetry(chunkId)
    }
}
