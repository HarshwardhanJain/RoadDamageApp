package com.example.roaddamageapp

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.Configuration
import com.example.roaddamageapp.worker.RoadWorkerFactory
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class RoadDamageApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: RoadWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                RECORDING_CHANNEL_ID,
                "Survey Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shown while a road survey is being recorded" }
        )
    }

    companion object {
        const val RECORDING_CHANNEL_ID = "recording_channel"
    }
}
