package com.example.mumbailocalwo.data.model

/** One stop in a train's schedule. */
data class StopEvent(
    val stationId: Int,
    val stationCode: String,
    val stationName: String,
    val minutesFromMidnight: Int,
    val platform: String?,
    val doorSide: String?,  // L, R, B, or null
)
