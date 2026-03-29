package com.example.roaddamageapp.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileHelper {

    private val timestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    /**
     * Root: <app-files>/recordings/course_{courseId}/{DAY|NIGHT}/
     */
    private fun courseDir(context: Context, courseId: Long, timeOfDay: String): File {
        val dir = File(context.filesDir, "recordings/course_$courseId/$timeOfDay")
        dir.mkdirs()
        return dir
    }

    /**
     * Returns a new .mp4 file path for a video chunk.
     * Pattern: recordings/course_{id}/{DAY|NIGHT}/chunk_20260324_123045.mp4
     */
    fun newVideoChunkFile(context: Context, courseId: Long, timeOfDay: String): File {
        val ts = timestampFormat.format(Date())
        return File(courseDir(context, courseId, timeOfDay), "chunk_$ts.mp4")
    }

    /**
     * Returns the companion GPS JSON file for a given video file.
     * Same directory, same base name, .json extension.
     * e.g. chunk_20260324_123045.json
     */
    fun gpsFileFor(videoFile: File): File {
        return File(videoFile.parent, videoFile.nameWithoutExtension + ".json")
    }

    /**
     * Returns the directory for complaint media (photos / short videos).
     */
    fun complaintsDir(context: Context): File {
        val dir = File(context.filesDir, "complaints")
        dir.mkdirs()
        return dir
    }

    fun newComplaintPhotoFile(context: Context): File {
        val ts = timestampFormat.format(Date())
        return File(complaintsDir(context), "photo_$ts.jpg")
    }

    fun newComplaintVideoFile(context: Context): File {
        val ts = timestampFormat.format(Date())
        return File(complaintsDir(context), "video_$ts.mp4")
    }
}
