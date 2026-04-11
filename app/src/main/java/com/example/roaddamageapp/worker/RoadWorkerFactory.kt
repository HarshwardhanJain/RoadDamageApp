package com.example.roaddamageapp.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.roaddamageapp.data.local.dao.ComplaintDao
import com.example.roaddamageapp.data.local.dao.SurveyDao
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.dao.VideoChunkDao
import com.example.roaddamageapp.data.remote.ApiService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Custom WorkerFactory that creates upload workers with their Hilt-injected dependencies.
 * This replaces the @HiltWorker / @AssistedInject approach, which requires KSP code
 * generation that can fail silently on certain toolchain versions.
 */
@Singleton
class RoadWorkerFactory @Inject constructor(
    private val apiService: ApiService,
    private val complaintDao: ComplaintDao,
    private val videoChunkDao: VideoChunkDao,
    private val courseDao: SurveyDao,
    private val uploadQueueDao: UploadQueueDao
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? = when (workerClassName) {
        ComplaintUploadWorker::class.java.name -> ComplaintUploadWorker(
            appContext, workerParameters, apiService, complaintDao, uploadQueueDao
        )
        ChunkUploadWorker::class.java.name -> ChunkUploadWorker(
            appContext, workerParameters, apiService, videoChunkDao, courseDao, uploadQueueDao
        )
        else -> null
    }
}
