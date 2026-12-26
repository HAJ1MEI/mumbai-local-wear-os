package com.example.mumbailocalwo.presentation.departures

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.model.StationDirectionOption
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.components.Dot
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.presentation.components.rememberServiceNow
import com.example.mumbailocalwo.presentation.theme.lineColor
import com.example.mumbailocalwo.presentation.theme.lineName

private data class DirectionRow(val option: StationDirectionOption, val nextDeparture: Int?)

/** Which way are you going? Each direction shows its next train. */
@Composable
fun DirectionsScreen(stationId: Int, onDirection: (line: String, direction: String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.getInstance(context) }
    val now by rememberServiceNow()
    val station by produceState<com.example.mumbailocalwo.data.model.Station?>(null, stationId) {
        value = repo.getStation(stationId)
    }
    val rows by produceState<List<DirectionRow>?>(null, station, now) {
        val at = station ?: return@produceState
        value = repo.getStationDirections(stationId).map { option ->
            val board = repo.getBoard(at, option.lineCode, option.directionFlag, now.day)
            DirectionRow(option, board.firstOrNull { it.depart >= now.minute }?.depart)
        }
    }
    val directions = rows ?: return

    ListScreen { spec ->
        item(key = "title") { Header(spec, station?.name.orEmpty()) }
        if (directions.isEmpty()) item(key = "none") { Message(R.drawable.ic_train, "No trains found") }
        items(directions, key = { it.option.lineCode + it.option.directionFlag }) { (option, next) ->
            FilledTonalButton(
                onClick = { onDirection(option.lineCode, option.directionFlag) },
                modifier = fullWidth(spec),
                transformation = SurfaceTransformation(spec),
                label = { Text(option.shortLabel, maxLines = 2) },
                secondaryLabel = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(lineColor(option.lineCode))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            lineName(option.lineCode) +
                                (next?.let { " · ${ServiceTime.clock(it)}" } ?: " · no more today"),
                            maxLines = 2
                        )
                    }
                }
            )
        }
    }
}
