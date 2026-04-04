package com.example.roaddamageapp.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.roaddamageapp.data.local.dao.*
import com.example.roaddamageapp.data.local.entity.*

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE complaints ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE courses ADD COLUMN serverSurveyId TEXT")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE courses ADD COLUMN reviewStatus TEXT NOT NULL DEFAULT ''")
    }
}

@Database(
    entities = [
        CourseEntity::class,
        VideoChunkEntity::class,
        GpsPointEntity::class,
        DamageDetectionEntity::class,
        ComplaintEntity::class,
        UploadQueueEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun videoChunkDao(): VideoChunkDao
    abstract fun gpsPointDao(): GpsPointDao
    abstract fun damageDetectionDao(): DamageDetectionDao
    abstract fun complaintDao(): ComplaintDao
    abstract fun uploadQueueDao(): UploadQueueDao
}
