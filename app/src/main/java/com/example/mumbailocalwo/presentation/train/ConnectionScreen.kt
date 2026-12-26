package com.example.mumbailocalwo.presentation.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.Leg
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.edgeFade
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.presentation.components.platformText
import com.example.mumbailocalwo.presentation.components.trainSummary
import com.example.mumbailocalwo.presentation.theme.lineColor
import com.example.mumbailocalwo.presentation.theme.lineName
import com.example.mumbailocalwo.presentation.theme.tabular

data class ConnectionArgs(val from: Int, val via: Int, val to: Int, val firstTrain: Int, val secondTrain: Int)

/** Both trains of a trip with a change, and how long you have between them. */
@Composable
fun ConnectionScreen(args: ConnectionArgs, onLeg: (Leg) -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.getInstance(context) }
    val result by produceState<Result<Journey>?>(null, args) {
        value = runCatching {
            val from = checkNotNull(repo.getStation(args.from))
            val via = checkNotNull(repo.getStation(args.via))
            val to = checkNotNull(repo.getStation(args.to))
            Journey(
                listOf(
                    checkNotNull(repo.getLeg(args.firstTrain, from, via)),
                    checkNotNull(repo.getLeg(args.secondTrain, via, to))
                )
            )
        }
    }
    val journey = (result ?: return).getOrNull()

    ListScreen { spec ->
        if (journey == null) {
            item { Message(R.drawable.ic_warning, "Trip not found", "The timetable may have changed.") }
            return@ListScreen
        }
        item { Header(spec, "${journey.first.fromName} → ${journey.last.toName}") }
        item { LegCard(journey.first, { onLeg(journey.first) }, fullWidth(spec), SurfaceTransformation(spec)) }
        item {
            Text(
                "Change at ${journey.first.toName}\n" +
                    "${ServiceTime.duration(journey.last.depart - journey.first.arrive)} between trains",
                edgeFade(spec).fillMaxWidth().padding(vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
        item { LegCard(journey.last, { onLeg(journey.last) }, fullWidth(spec), SurfaceTransformation(spec)) }
        item {
            Text(
                "${ServiceTime.duration(journey.duration)} in total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegCard(leg: Leg, onClick: () -> Unit, modifier: Modifier, transformation: SurfaceTransformation) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Card(onClick = onClick, modifier = modifier, transformation = transformation) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "${lineName(leg.train.lineCode)} to ${leg.train.destStationName.orEmpty()}",
                style = MaterialTheme.typography.labelMedium,
                color = lineColor(leg.train.lineCode)
            )
            Text("${ServiceTime.clock(leg.depart)}  ${leg.fromName}", style = MaterialTheme.typography.titleSmall.tabular)
            Text(trainSummary(leg.train, leg.platform), style = MaterialTheme.typography.labelMedium, color = muted)
            Text("${ServiceTime.clock(leg.arrive)}  ${leg.toName}", style = MaterialTheme.typography.titleSmall.tabular)
            platformText(leg.alightPlatform)?.let {
                Text("Arrives $it", style = MaterialTheme.typography.labelMedium, color = muted)
            }
        }
    }
}
