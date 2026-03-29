package com.example.roaddamageapp.util

import java.util.Calendar

object TimeHelper {

    /**
     * Returns "DAY" between 06:00 and 18:59 (inclusive), "NIGHT" otherwise.
     * Used to segregate video chunks into day/night folders.
     */
    fun getTimeOfDay(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (hour in 6..18) "DAY" else "NIGHT"
    }

    /** Epoch millis of the current moment. */
    fun nowMillis(): Long = System.currentTimeMillis()
}
