package com.example.roaddamageapp.di

import android.content.Context
import androidx.room.Room
import com.example.roaddamageapp.data.local.AppDatabase
import com.example.roaddamageapp.data.local.MIGRATION_1_2
import com.example.roaddamageapp.data.local.MIGRATION_2_3
import com.example.roaddamageapp.data.local.MIGRATION_3_4
import com.example.roaddamageapp.data.local.dao.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "road_damage.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

    @Provides fun provideCourseDao(db: AppDatabase): CourseDao = db.courseDao()
    @Provides fun provideVideoChunkDao(db: AppDatabase): VideoChunkDao = db.videoChunkDao()
    @Provides fun provideGpsPointDao(db: AppDatabase): GpsPointDao = db.gpsPointDao()
    @Provides fun provideDamageDetectionDao(db: AppDatabase): DamageDetectionDao = db.damageDetectionDao()
    @Provides fun provideComplaintDao(db: AppDatabase): ComplaintDao = db.complaintDao()
    @Provides fun provideUploadQueueDao(db: AppDatabase): UploadQueueDao = db.uploadQueueDao()
}
