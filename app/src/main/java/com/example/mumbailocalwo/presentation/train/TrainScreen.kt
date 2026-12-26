package com.example.mumbailocalwo.presentation.train

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.model.StopEvent
import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.live.LiveCache
import com.example.mumbailocalwo.live.LiveStatusParser
import com.example.mumbailocalwo.live.locateTrain
import com.example.mumbailocalwo.live.model.LiveStatus
import com.example.mumbailocalwo.live.model.SingleTrainLiveInfo
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.LiveText
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.doorText
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.presentation.components.platformText
import com.example.mumbailocalwo.presentation.components.rememberServiceNow
import com.example.mumbailocalwo.presentation.components.trainSummary
import com.example.mumbailocalwo.presentation.theme.lineColor
import com.example.mumbailocalwo.presentation.theme.tabular
import com.example.mumbailocalwo.domain.ServiceTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class TrainState(
    val loaded: Boolean = false,
    val train: Train? = null,
    val stops: List<StopEvent> = emptyList(),
    /** The part of the route the user rides. */
    val board: Int = 0,
    val alight: Int = 0,
    val liveSupported: Boolean = false,
    val liveLoading: Boolean = false,
    val liveFailed: Boolean = false,
    val live: LiveStatus? = null,
    val passengers: Int = 0,
)

class TrainViewModel(app: Application, args: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = TimetableRepository.getInstance(app)
    private val _state = MutableStateFlow(TrainState())
    val state: StateFlow<TrainState> = _state.asStateFlow()

    init {
        val trainId = args.get<String>("train")?.toIntOrNull() ?: 0
        val from = args.get<String>("from")?.toIntOrNull()
        val to = args.get<String>("to")?.toIntOrNull()
        viewModelScope.launch {
            val train = repo.getTrainById(trainId)
            val stops = repo.getTrainStops(trainId)
            val board = stops.indexOfFirst { it.stationId == from }.coerceAtLeast(0)
            val alight = stops.indexOfFirst { it.stationId == to }.takeIf { it > board } ?: stops.lastIndex
            _state.value = TrainState(
                loaded = true,
                train = train,
                stops = stops,
                board = board,
                alight = alight,
                liveSupported = train != null && repo.liveClient.isLineSupported(train.lineCode),
                live = train?.trainNumber?.let(LiveCache::getStatusForTrain)
            )
            if (repo.preferences.autoLiveEnabled) refresh()
        }
    }

    fun refresh() {
        val current = _state.value
        val number = current.train?.trainNumber ?: return
        if (!current.liveSupported || current.liveLoading) return
        viewModelScope.launch {
            _state.update { it.copy(liveLoading = true, liveFailed = false) }
            val info = repo.liveClient.fetchSingleTrainInfo(number).getOrNull()
            _state.update {
                it.copy(
                    liveLoading = false,
                    liveFailed = info == null,
                    live = info?.toStatus() ?: it.live,
                    passengers = info?.passengerCount ?: it.passengers
                )
            }
        }
    }
}

/** The single-train report gives its delay separately from the message. */
private fun SingleTrainLiveInfo.toStatus(): LiveStatus? = message?.takeIf(String::isNotBlank)
    ?.let(LiveStatusParser::parse)
    ?.let { it.copy(delayMinutes = it.delayMinutes ?: delayMinutes, lessAccurate = it.lessAccurate || !isAccurate) }

/** One train: where it is now, and the stops along your ride. */
@Composable
fun TrainScreen(vm: TrainViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val now by rememberServiceNow()
    var showAll by rememberSaveable { mutableStateOf(false) }
    if (!state.loaded) return
    val train = state.train

    if (train == null || state.stops.isEmpty()) {
        ListScreen { item { Message(R.drawable.ic_warning, "Train not found", "The timetable may have changed.") } }
        return
    }

    val runsToday = train.runsOn(now.day)
    val position = remember(state.stops, state.live, runsToday) {
        if (runsToday) locateTrain(state.stops, state.live) else null
    }
    val shown = if (showAll) state.stops.indices else state.board..state.alight
    val hidden = state.stops.size - (state.alight - state.board + 1)

    ListScreen(spacing = 0.dp) { spec ->
        item(key = "title") { Header(spec, "Train to ${train.destStationName.orEmpty()}") }
        item(key = "facts") {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    trainSummary(train, state.stops[state.board].platform),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    listOfNotNull(train.trainNumber?.let { "No. $it" }, daysText(train)).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (runsToday) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
            }
        }
        if (state.liveSupported && runsToday) {
            item(key = "live") {
                Card(
                    onClick = vm::refresh,
                    modifier = fullWidth(spec),
                    transformation = SurfaceTransformation(spec)
                ) {
                    val live = state.live
                    if (live != null) {
                        LiveText(live)
                    } else {
                        Text(
                            if (state.liveFailed) "Live status unavailable" else "No live reports yet",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(
                        when {
                            state.liveLoading -> "Updating…"
                            state.passengers > 0 -> "${state.passengers} riders · tap to refresh"
                            else -> "Tap to refresh"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        itemsIndexed(shown.toList(), key = { _, stop -> "stop-$stop" }) { row, index ->
            StopRow(
                stop = state.stops[index],
                line = lineColor(train.lineCode),
                role = when (index) {
                    state.board -> StopRole.BOARD
                    state.alight -> StopRole.ALIGHT
                    in state.board..state.alight -> StopRole.PASS
                    else -> StopRole.OUTSIDE
                },
                isFirst = row == 0,
                isLast = row == shown.count() - 1,
                modifier = Modifier.graphicsLayer {
                    // Fade only: shrinking rows would break the continuous line.
                    val edge = minOf(scrollProgress.bottomOffsetFraction, 1f - scrollProgress.topOffsetFraction)
                    alpha = (edge / 0.2f).coerceIn(0f, 1f)
                },
                trainHere = position?.stopIndex == index && !position.betweenStops,
                trainJustLeft = position?.stopIndex == index && position.betweenStops
            )
        }

        if (hidden > 0) {
            item(key = "all") {
                Column(Modifier.padding(top = 8.dp)) {
                    ActionButton(
                        spec,
                        label = if (showAll) "Show my stops" else "Show all ${state.stops.size} stops",
                        onClick = { showAll = !showAll }
                    )
                }
            }
        }
    }
}

private enum class StopRole { BOARD, ALIGHT, PASS, OUTSIDE }

/** A stop on the vertical line diagram. The amber marker shows where the train is. */
@Composable
private fun StopRow(
    stop: StopEvent,
    line: Color,
    role: StopRole,
    isFirst: Boolean,
    isLast: Boolean,
    trainHere: Boolean,
    trainJustLeft: Boolean,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isEnd = role == StopRole.BOARD || role == StopRole.ALIGHT
    val rail = if (role == StopRole.OUTSIDE) colors.outlineVariant else line
    val marker = colors.primary
    val background = colors.background
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (isEnd) 46.dp else 32.dp)
            .drawBehind {
                val x = 20.dp.toPx()
                val center = size.height / 2
                drawLine(rail, Offset(x, if (isFirst) center else 0f), Offset(x, if (isLast) center else size.height), 3.dp.toPx())
                drawCircle(rail, (if (isEnd) 7.dp else 4.dp).toPx(), Offset(x, center))
                if (isEnd) drawCircle(background, 3.5.dp.toPx(), Offset(x, center))
                if (trainHere) drawCircle(marker, 8.dp.toPx(), Offset(x, center))
                if (trainJustLeft) drawCircle(marker, 6.dp.toPx(), Offset(x, size.height - 6.dp.toPx()))
            }
            .padding(start = 34.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stop.stationName,
                style = if (isEnd) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                color = when {
                    trainHere -> colors.primary
                    isEnd -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val note = when (role) {
                StopRole.BOARD -> platformText(stop.platform)
                StopRole.ALIGHT -> listOfNotNull(platformText(stop.platform), doorText(stop.doorSide)).joinToString(" · ")
                else -> null
            }
            if (!note.isNullOrEmpty()) {
                Text(note, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Text(
            ServiceTime.clock(stop.minutesFromMidnight),
            style = (if (isEnd) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).tabular,
            color = if (isEnd) colors.onSurface else colors.onSurfaceVariant
        )
    }
}

private fun daysText(train: Train): String {
    val days = DayOfWeek.entries.filter(train::runsOn)
    fun name(day: DayOfWeek) = day.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return when {
        days.size == 7 -> "Daily"
        days.isEmpty() -> "Not running"
        days.size > 2 && days.last().value - days.first().value == days.size - 1 ->
            "${name(days.first())}–${name(days.last())}"
        days.size >= 5 -> "Not " + (DayOfWeek.entries - days.toSet()).joinToString(", ", transform = ::name)
        else -> days.joinToString(", ", transform = ::name)
    }
}
