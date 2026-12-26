package com.example.mumbailocalwo.presentation.components

import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.live.LiveSnapshot
import com.example.mumbailocalwo.live.model.LiveKind
import com.example.mumbailocalwo.live.model.LiveStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveState(
    val supported: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val snapshot: LiveSnapshot? = null,
) {
    fun statusFor(train: Train): LiveStatus? = snapshot?.statusFor(train.trainNumber)
    fun delayOf(train: Train): Int = statusFor(train)?.delayMinutes ?: 0

    /** True when the train was reported past the station where the trip starts. */
    fun hasLeft(journey: Journey): Boolean {
        val status = statusFor(journey.first.train) ?: return false
        return status.kind == LiveKind.CROSSED && status.location.equals(journey.first.fromName, ignoreCase = true)
    }
}

/** Loads live status for the trains leaving one station. */
class LiveTracker(private val repo: TimetableRepository, private val scope: CoroutineScope) {
    private companion object {
        const val REFRESH_AFTER_MILLIS = 2 * 60_000L
    }

    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    private var stationCode: String? = null
    private var lines: Set<String> = emptySet()
    private var job: Job? = null

    fun track(station: Station, journeys: List<Journey>) {
        val code = station.liveCode ?: station.code
        val newLines = journeys.map { it.first.train.lineCode }.filter(repo.liveClient::isLineSupported).toSet()
        if (code != stationCode || newLines != lines) {
            job?.cancel()
            stationCode = code
            lines = newLines
            _state.value = LiveState(supported = newLines.isNotEmpty())
        }
        refreshIfStale()
    }

    /** Called while a screen is visible. Does nothing when the user turned live status off. */
    fun refreshIfStale() {
        val age = _state.value.snapshot?.ageMillis
        if (repo.preferences.autoLiveEnabled && (age == null || age > REFRESH_AFTER_MILLIS)) refresh(force = false)
    }

    fun refresh(force: Boolean = true) {
        val code = stationCode ?: return
        if (lines.isEmpty() || job?.isActive == true) return
        job = scope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            val snapshot = repo.liveClient.getSnapshot(lines, code, force)
            _state.update {
                it.copy(loading = false, failed = snapshot == null, snapshot = snapshot ?: it.snapshot)
            }
        }
    }
}
