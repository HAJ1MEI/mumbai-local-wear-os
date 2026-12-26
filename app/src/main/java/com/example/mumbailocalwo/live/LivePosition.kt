package com.example.mumbailocalwo.live

import com.example.mumbailocalwo.data.model.StopEvent
import com.example.mumbailocalwo.live.model.LiveKind
import com.example.mumbailocalwo.live.model.LiveStatus
import java.util.Locale

/** Where a train is along its stops: at [stopIndex], or between it and the next stop. */
data class LivePosition(val stopIndex: Int, val betweenStops: Boolean)

/** Places a reported location on a train's list of stops, or returns null if it does not match. */
fun locateTrain(stops: List<StopEvent>, status: LiveStatus?): LivePosition? {
    val location = status?.location?.takeIf { it.isNotBlank() } ?: return null
    fun between(index: Int) = LivePosition(index, betweenStops = index < stops.lastIndex)

    return when (status.kind) {
        LiveKind.BETWEEN -> {
            val ends = location.split("-").map { findStop(stops, it) }
            val known = ends.filter { it >= 0 }
            when {
                known.isEmpty() -> null
                known.size > 1 || ends.first() >= 0 -> between(known.min())
                else -> between((known.first() - 1).coerceAtLeast(0)) // only the far end is a stop
            }
        }
        LiveKind.CROSSED -> findStop(stops, location).takeIf { it >= 0 }?.let(::between)
        else -> findStop(stops, location).takeIf { it >= 0 }?.let { LivePosition(it, betweenStops = false) }
    }
}

private fun findStop(stops: List<StopEvent>, rawName: String): Int {
    val name = simplify(rawName)
    if (name.isEmpty()) return -1
    val names = stops.map { simplify(it.stationName) }
    val exact = stops.indices.firstOrNull { names[it] == name || simplify(stops[it].stationCode) == name }
    return exact
        ?: names.indexOfFirst { it.startsWith(name) || name.startsWith(it) }
}

private fun simplify(name: String) = name.lowercase(Locale.ROOT)
    .replace(" junction", "").replace(" jn", "").trim()
