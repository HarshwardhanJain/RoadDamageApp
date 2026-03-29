package com.example.roaddamageapp.data.location

import android.location.Location
import com.example.roaddamageapp.data.local.dao.GpsPointDao
import com.example.roaddamageapp.data.local.entity.GpsPointEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists GPS track points both to Room DB and to a companion JSON file
 * that gets uploaded alongside each video chunk.
 */
@Singleton
class GpsTrackWriter @Inject constructor(
    private val gpsPointDao: GpsPointDao
) {
    /**
     * Call once per GPS fix during recording.
     * Writes to Room immediately; JSON file is flushed at chunk end via [flushToFile].
     */
    suspend fun record(chunkId: Long, location: Location) {
        val entity = GpsPointEntity(
            chunkId = chunkId,
            timestamp = location.time,
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = location.altitude,
            speed = location.speed,
            accuracy = location.accuracy
        )
        gpsPointDao.insert(entity)
    }

    /**
     * Writes all recorded points for [chunkId] to [jsonFile].
     * Call this when a chunk finishes recording.
     */
    suspend fun flushToFile(chunkId: Long, jsonFile: File) = withContext(Dispatchers.IO) {
        val points = gpsPointDao.getPointsForChunk(chunkId)
        val array = JSONArray()
        points.forEach { p ->
            array.put(JSONObject().apply {
                put("timestamp", p.timestamp)
                put("lat", p.latitude)
                put("lng", p.longitude)
                put("alt", p.altitude)
                put("speed", p.speed)
                put("accuracy", p.accuracy)
            })
        }
        jsonFile.writeText(array.toString(2))
    }

    /**
     * Calculates total route distance in metres from GPS points using haversine.
     * Used to show course summary.
     */
    suspend fun calculateDistanceMetres(courseId: Long, gpsPointDao: GpsPointDao): Float {
        val points = gpsPointDao.getPointsForCourse(courseId)
        if (points.size < 2) return 0f
        var total = 0f
        val result = FloatArray(1)
        for (i in 1 until points.size) {
            android.location.Location.distanceBetween(
                points[i - 1].latitude, points[i - 1].longitude,
                points[i].latitude, points[i].longitude,
                result
            )
            total += result[0]
        }
        return total
    }
}
