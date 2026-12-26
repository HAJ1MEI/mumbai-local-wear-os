package com.example.mumbailocalwo.live

import com.example.mumbailocalwo.live.model.LiveStatus
import com.example.mumbailocalwo.live.model.SingleTrainLiveInfo
import java.util.concurrent.ConcurrentHashMap

/** Live statuses by train number, and when they were fetched. */
data class LiveSnapshot(val statuses: Map<String, LiveStatus>, val fetchedAtMillis: Long) {
    val ageMillis: Long get() = System.currentTimeMillis() - fetchedAtMillis

    fun statusFor(trainNumber: String?): LiveStatus? {
        val number = trainNumber?.trim() ?: return null
        return statuses[number] ?: statuses[number.trimStart('0')]
    }
}

/** In-memory cache of live responses, shared by all screens. */
object LiveCache {
    const val FRESH_MILLIS = 60_000L
    private const val USABLE_MILLIS = 15 * 60_000L

    private val byStation = ConcurrentHashMap<String, LiveSnapshot>()
    private val byTrain = ConcurrentHashMap<String, SingleTrainLiveInfo>()

    fun saveBulk(lineCode: String, stationCode: String, statuses: Map<String, LiveStatus>) {
        byStation["$lineCode:$stationCode"] = LiveSnapshot(statuses, System.currentTimeMillis())
    }

    fun getBulk(lineCode: String, stationCode: String): LiveSnapshot? =
        byStation["$lineCode:$stationCode"]?.takeIf { it.ageMillis < USABLE_MILLIS }

    /** The most recent list status for a train, whichever station it was fetched for. */
    fun getStatusForTrain(trainNumber: String): LiveStatus? = byStation.values
        .filter { it.ageMillis < USABLE_MILLIS }
        .sortedByDescending { it.fetchedAtMillis }
        .firstNotNullOfOrNull { it.statusFor(trainNumber) }

    fun saveSingleTrainInfo(info: SingleTrainLiveInfo) {
        byTrain[info.trainNumber] = info
    }

    fun getSingleTrainInfo(trainNumber: String): SingleTrainLiveInfo? =
        byTrain[trainNumber]?.takeIf { System.currentTimeMillis() - it.fetchedAtMillis < USABLE_MILLIS }
}
