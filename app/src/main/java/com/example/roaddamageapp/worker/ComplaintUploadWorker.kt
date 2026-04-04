package com.example.roaddamageapp.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.roaddamageapp.data.local.dao.ComplaintDao
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.remote.ApiService
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class ComplaintUploadWorker(
    context: Context,
    params: WorkerParameters,
    private val apiService: ApiService,
    private val complaintDao: ComplaintDao,
    private val uploadQueueDao: UploadQueueDao
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_QUEUE_ID = "queue_id"
        private val IMAGE_MEDIA = "image/jpeg".toMediaType()
        private val TEXT_MEDIA  = "text/plain".toMediaType()
    }

    override suspend fun doWork(): Result {
        val queueId = inputData.getLong(KEY_QUEUE_ID, -1L)
        if (queueId < 0) return Result.failure()

        val queueEntry = uploadQueueDao.getById(queueId) ?: return Result.failure()
        val complaint  = complaintDao.getById(queueEntry.itemId) ?: return Result.failure()

        uploadQueueDao.updateStatus(queueId, "IN_PROGRESS", id.toString())
        complaintDao.updateUploadStatus(complaint.id, "UPLOADING")

        return try {
            val photoPart: MultipartBody.Part? = complaint.localMediaPath?.let { path ->
                val file = File(path)
                if (file.exists()) MultipartBody.Part.createFormData(
                    "photo", file.name, file.asRequestBody(IMAGE_MEDIA)
                ) else null
            }

            val response = apiService.submitComplaint(
                title       = complaint.title.toRequestBody(TEXT_MEDIA),
                description = complaint.description.toRequestBody(TEXT_MEDIA),
                damageType  = complaint.damageType.toRequestBody(TEXT_MEDIA),
                latitude    = complaint.latitude.toString().toRequestBody(TEXT_MEDIA),
                longitude   = complaint.longitude.toString().toRequestBody(TEXT_MEDIA),
                photo       = photoPart
            )

            complaintDao.markSubmitted(complaint.id, response.id)
            // Immediately pull server status so the card transitions to IN_REVIEW
            runCatching {
                val serverComplaint = apiService.getComplaint(response.id)
                complaintDao.updateReviewStatus(response.id, serverComplaint.status)
            }
            uploadQueueDao.updateStatus(queueId, "DONE", id.toString())
            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("ComplaintUploadWorker", "Upload failed for complaint ${complaint.id}: ${e.message}", e)
            if (runAttemptCount >= 3) {
                uploadQueueDao.markFailed(queueId, System.currentTimeMillis(), e.message)
                complaintDao.incrementRetry(complaint.id)
                Result.failure()
            } else {
                uploadQueueDao.updateStatus(queueId, "QUEUED")
                complaintDao.updateUploadStatus(complaint.id, "PENDING")
                Result.retry()
            }
        }
    }
}
