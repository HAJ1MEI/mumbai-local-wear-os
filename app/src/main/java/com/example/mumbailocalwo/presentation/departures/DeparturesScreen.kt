package com.example.mumbailocalwo.presentation.departures

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.domain.TrainFilter
import com.example.mumbailocalwo.domain.splitAt
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.Dot
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.JourneyCard
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.LiveState
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.StayAtTop
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.presentation.components.rememberServiceNow
import com.example.mumbailocalwo.presentation.theme.lineColor
import com.example.mumbailocalwo.presentation.theme.tabular
import java.time.Instant

/** Upcoming trains, next one first. Used for a trip and for a station board. */
@Composable
fun DeparturesScreen(
    onJourney: (Journey) -> Unit,
    onReturnTrip: (fromId: Int, toId: Int) -> Unit,
    vm: DeparturesViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val live by vm.live.state.collectAsStateWithLifecycle()
    val now by rememberServiceNow()
    var filter by rememberSaveable { mutableStateOf<TrainFilter?>(null) }
    var showEarlier by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(now) { vm.onTime(now) }

    val from = state.from
    if (state.loading || from == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val trains = remember(state.today, now, live.snapshot, filter) {
        splitAt(state.today.filter { filter.accepts(it) }, now.minute, live::hasLeft, live::delayOf)
    }
    val tomorrow = remember(state.tomorrow, filter) { state.tomorrow.orEmpty().filter { filter.accepts(it) } }
    val to = state.to
    val isBoard = to == null

    val next = trains.upcoming.firstOrNull { live.statusFor(it.first.train)?.isCancelled != true }
    val listState = rememberTransformingLazyColumnState()
    StayAtTop(listState, contents = live.snapshot)

    ListScreen(state = listState) { spec ->
        item(key = "title") {
            Title(
                title = if (to != null) "${from.name} → ${to.name}" else from.name,
                subtitle = state.boardLabel,
                line = state.boardLine,
                live = live,
                onRefresh = { vm.live.refresh() }
            )
        }
        item(key = "filters") { FilterRow(filter, onChange = { filter = it }) }

        items(trains.upcoming, key = { it.key }) { journey ->
            JourneyCard(
                journey = journey,
                minutesAway = journey.depart + live.delayOf(journey.first.train).coerceAtLeast(0) - now.minute,
                live = live.statusFor(journey.first.train),
                onClick = { onJourney(journey) },
                modifier = fullWidth(spec),
                transformation = SurfaceTransformation(spec),
                highlighted = journey === next,
                showDestination = isBoard
            )
        }
        if (trains.upcoming.isEmpty()) {
            item(key = "none") {
                Message(
                    icon = R.drawable.ic_train,
                    title = if (filter == null) "No more trains today" else "No more ${filter?.label} trains today",
                    detail = if (state.today.isEmpty() && tomorrow.isEmpty() && !isBoard && filter == null) {
                        "No route with one change or fewer connects these stations."
                    } else null
                )
            }
        }
        if (tomorrow.isNotEmpty()) {
            item(key = "tomorrow") { Header(spec, now.nextDayName.replaceFirstChar { it.uppercase() }) }
            items(tomorrow, key = { "tomorrow-${it.key}" }) { journey ->
                JourneyCard(
                    journey = journey,
                    minutesAway = null,
                    live = null,
                    onClick = { onJourney(journey) },
                    modifier = fullWidth(spec),
                    transformation = SurfaceTransformation(spec),
                    showDestination = isBoard
                )
            }
        }

        if (to != null) {
            item(key = "return") {
                ActionButton(spec, "Return trip", { onReturnTrip(to.id, from.id) }, R.drawable.ic_swap)
            }
            item(key = "save") {
                ActionButton(
                    spec,
                    label = if (state.saved) "Saved to Home" else "Save to Home",
                    onClick = vm::toggleSaved,
                    icon = if (state.saved) R.drawable.ic_star else R.drawable.ic_star_outline
                )
            }
        }
        if (trains.earlier.isNotEmpty()) {
            item(key = "earlier") {
                ActionButton(
                    spec,
                    label = if (showEarlier) "Hide earlier trains" else "Earlier trains",
                    onClick = { showEarlier = !showEarlier },
                    icon = R.drawable.ic_history
                )
            }
            if (showEarlier) {
                items(trains.earlier.asReversed(), key = { "earlier-${it.key}" }) { journey ->
                    JourneyCard(
                        journey = journey,
                        minutesAway = null,
                        live = live.statusFor(journey.first.train),
                        onClick = { onJourney(journey) },
                        modifier = fullWidth(spec),
                        transformation = SurfaceTransformation(spec),
                        showDestination = isBoard
                    )
                }
            }
        }
    }
}

private fun TrainFilter?.accepts(journey: Journey) = this == null || journey.legs.all { matches(it.train) }

/** Where you are going, and how fresh the live data is. Tapping it refreshes. */
@Composable
private fun Title(title: String, subtitle: String?, line: String?, live: LiveState, onRefresh: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(
                enabled = live.supported && !live.loading,
                onClickLabel = "Refresh live status",
                onClick = onRefresh
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (line != null) Dot(lineColor(line))
                Text(subtitle, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (live.supported && !live.loading) {
                Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(12.dp), tint = muted)
            }
            Text(liveCaption(live), style = MaterialTheme.typography.labelSmall.tabular, color = muted)
        }
    }
}

private fun liveCaption(live: LiveState): String = when {
    !live.supported -> "Timetable only"
    live.loading -> "Checking live status…"
    live.failed -> "Live status unavailable"
    live.snapshot == null -> "Get live status"
    else -> "Live at " + Instant.ofEpochMilli(live.snapshot.fetchedAtMillis).atZone(ServiceTime.ZONE)
        .let { ServiceTime.clock(it.hour * 60 + it.minute) }
}

/** Fast, Slow or AC. Tapping the selected one clears it. */
@Composable
private fun FilterRow(selected: TrainFilter?, onChange: (TrainFilter?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TrainFilter.entries.forEach { filter ->
            val on = filter == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(if (on) colors.primary else colors.surfaceContainer)
                    .toggleable(on, role = Role.Checkbox) { onChange(if (it) filter else null) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    filter.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) colors.onPrimary else colors.onSurface
                )
            }
        }
    }
}
