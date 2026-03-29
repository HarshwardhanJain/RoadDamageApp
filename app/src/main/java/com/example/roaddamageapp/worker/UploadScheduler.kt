package com.example.roaddamageapp.worker

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.entity.UploadQueueEntity
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UploadScheduler @Inject constructor(
    private val workManager: WorkManager,
    private val uploadQueueDao: UploadQueueDao
) {
    /**
     * Enqueue a chunk for upload.
     * @param chunkId  id from video_chunks table
     * @param wifiOnly true = only upload on unmetered (WiFi) network
     */
    suspend fun scheduleChunkUpload(chunkId: Long, wifiOnly: Boolean = false) {
        val queueId = uploadQueueDao.enqueue(
            UploadQueueEntity(itemType = "CHUNK", itemId = chunkId)
        )

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()

        val request = OneTimeWorkRequestBuilder<ChunkUploadWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(ChunkUploadWorker.KEY_QUEUE_ID to queueId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        uploadQueueDao.updateStatus(queueId, "QUEUED", request.id.toString())
        workManager.enqueue(request)
    }

    /**
     * Enqueue a complaint for upload.
     * @param complaintId id from complaints table
     * @param wifiOnly    true = only upload on unmetered (WiFi) network
     */
    suspend fun scheduleComplaintUpload(complaintId: Long, wifiOnly: Boolean = false) {
        val queueId = uploadQueueDao.enqueue(
            UploadQueueEntity(itemType = "COMPLAINT", itemId = complaintId)
        )

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()

        val request = OneTimeWorkRequestBuilder<ComplaintUploadWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(ComplaintUploadWorker.KEY_QUEUE_ID to queueId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        uploadQueueDao.updateStatus(queueId, "QUEUED", request.id.toString())
        workManager.enqueue(request)
    }

    /** Re-enqueue all PENDING/FAILED items (e.g. on app restart). */
    suspend fun retryFailed(wifiOnly: Boolean = false) {
        uploadQueueDao.getQueued().forEach { entry ->
            when (entry.itemType) {
                "CHUNK"     -> scheduleChunkUpload(entry.itemId, wifiOnly)
                "COMPLAINT" -> scheduleComplaintUpload(entry.itemId, wifiOnly)
            }
        }
    }
}
