package com.example.mumbailocalwo.presentation.departures

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.mumbailocalwo.data.model.Route
import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.ServiceNow
import com.example.mumbailocalwo.presentation.components.LiveTracker
import com.example.mumbailocalwo.tile.refreshGlances
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class DeparturesState(
    val loading: Boolean = true,
    val from: Station? = null,
    /** Where the user is going, or null on a station board. */
    val to: Station? = null,
    val boardLine: String? = null,
    val boardLabel: String? = null,
    val day: DayOfWeek? = null,
    val today: List<Journey> = emptyList(),
    /** Loaded only once today is running out of trains. */
    val tomorrow: List<Journey>? = null,
    val saved: Boolean = false,
)

/** Trains between two stations, or every train from one station in one direction. */
class DeparturesViewModel(app: Application, args: SavedStateHandle) : AndroidViewModel(app) {
    private companion object {
        const val FEW_LEFT = 4
        const val TOMORROW_COUNT = 10
    }

    private val repo = TimetableRepository.getInstance(app)
    private val fromId = args.get<String>("from")?.toIntOrNull() ?: 0
    private val toId = args.get<String>("to")?.toIntOrNull()
    private val line = args.get<String>("line")
    private val direction = args.get<String>("direction")

    private val _state = MutableStateFlow(DeparturesState())
    val state: StateFlow<DeparturesState> = _state.asStateFlow()
    val live = LiveTracker(repo, viewModelScope)

    private var job: Job? = null

    /** Called when the screen appears and on every new minute. */
    fun onTime(now: ServiceNow) {
        live.refreshIfStale()
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            if (_state.value.day != now.day) load(now)
            val current = _state.value
            val left = current.today.count { it.depart >= now.minute }
            if (left < FEW_LEFT && current.tomorrow == null) {
                val tomorrow = journeys(current, now.day.plus(1)).take(TOMORROW_COUNT)
                _state.update { it.copy(tomorrow = tomorrow, loading = false) }
            } else {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    private suspend fun load(now: ServiceNow) {
        val from = repo.getStation(fromId) ?: return
        val to = toId?.let { repo.getStation(it) }
        val base = DeparturesState(
            from = from,
            to = to,
            boardLine = line,
            boardLabel = repo.takeIf { line != null }?.getStationDirections(fromId)
                ?.find { it.lineCode == line && it.directionFlag == direction }?.shortLabel,
            day = now.day,
            saved = to != null && Route(from, to) in repo.getSavedRoutes(),
        )
        val today = journeys(base, now.day)
        _state.value = base.copy(today = today)
        live.track(from, today)
        if (to != null) {
            repo.setCurrentRoute(Route(from, to))
            refreshGlances(getApplication())
        }
    }

    private suspend fun journeys(state: DeparturesState, day: DayOfWeek): List<Journey> {
        val from = state.from ?: return emptyList()
        return when {
            state.to != null -> repo.getJourneys(from, state.to, day)
            line != null && direction != null -> repo.getBoard(from, line, direction, day)
            else -> emptyList()
        }
    }

    fun toggleSaved() {
        val from = _state.value.from ?: return
        val to = _state.value.to ?: return
        val saved = !_state.value.saved
        repo.setSaved(Route(from, to), saved)
        _state.update { it.copy(saved = saved) }
    }
}
