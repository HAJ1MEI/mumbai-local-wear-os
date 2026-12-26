package com.example.mumbailocalwo.presentation.home

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.model.Route
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.ServiceNow
import com.example.mumbailocalwo.domain.splitAt
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.JourneyCard
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.LiveTracker
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.edgeFade
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.presentation.components.rememberServiceNow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class HomeState(
    val loaded: Boolean = false,
    val route: Route? = null,
    val timetable: Int = 0,
    val day: DayOfWeek? = null,
    val today: List<Journey> = emptyList(),
    val firstTomorrow: Journey? = null,
    val saved: List<Route> = emptyList(),
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TimetableRepository.getInstance(app)
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()
    val live = LiveTracker(repo, viewModelScope)
    private var job: Job? = null

    fun load(now: ServiceNow) {
        job?.cancel()
        job = viewModelScope.launch {
            val old = _state.value
            val timetable = repo.timetableGeneration
            val route = repo.getCurrentRoute()
            val today = when {
                route == null -> emptyList()
                route == old.route && now.day == old.day && timetable == old.timetable && old.today.isNotEmpty() -> old.today
                else -> repo.getJourneys(route.from, route.to, now.day)
            }
            val firstTomorrow = if (route != null && today.none { it.depart >= now.minute }) {
                repo.getJourneys(route.from, route.to, now.day.plus(1)).firstOrNull()
            } else null
            _state.value = HomeState(true, route, timetable, now.day, today, firstTomorrow, repo.getSavedRoutes())
            if (route != null) live.track(route.from, today)
        }
    }
}

/** Your next train first, then everything else. */
@Composable
fun HomeScreen(
    onRoute: (Route) -> Unit,
    onPlanTrip: () -> Unit,
    onStationBoard: () -> Unit,
    onSettings: () -> Unit,
    vm: HomeViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val live by vm.live.state.collectAsStateWithLifecycle()
    val now by rememberServiceNow()
    LaunchedEffect(now) { vm.load(now) }
    if (!state.loaded) return

    val route = state.route
    val upcoming = remember(state.today, now, live.snapshot) {
        splitAt(state.today, now.minute, live::hasLeft, live::delayOf).upcoming
            .filter { live.statusFor(it.first.train)?.isCancelled != true }
    }

    fun minutesAway(journey: Journey) =
        journey.depart + live.delayOf(journey.first.train).coerceAtLeast(0) - now.minute

    ListScreen { spec ->
        if (route == null) {
            item(key = "welcome") {
                Message(R.drawable.ic_train, "Where to?", "Pick a trip and your next train shows up here.")
            }
        } else {
            item(key = "route") {
                Text(
                    "${route.from.name} → ${route.to.name}",
                    modifier = edgeFade(spec).padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val next = upcoming.firstOrNull()
            val shown = next ?: state.firstTomorrow
            if (shown != null) {
                item(key = "next") {
                    val status = if (next != null) live.statusFor(next.first.train) else null
                    JourneyCard(
                        journey = shown,
                        minutesAway = next?.let(::minutesAway),
                        live = status,
                        onClick = { onRoute(route) },
                        modifier = fullWidth(spec),
                        transformation = SurfaceTransformation(spec),
                        highlighted = true,
                        footer = if (next == null) "First train ${now.nextDayName}" else laterText(upcoming.drop(1).take(3).map(::minutesAway))
                    )
                }
            } else {
                item(key = "next") { Message(R.drawable.ic_train, "No trains found") }
            }
            item(key = "return") {
                ActionButton(
                    spec, "Return trip", { onRoute(route.reversed()) }, R.drawable.ic_swap,
                    secondary = "From ${route.to.name}"
                )
            }
        }

        items(state.saved.filter { it != route }, key = { "saved-${it.from.id}-${it.to.id}" }) { saved ->
            ActionButton(spec, "${saved.from.name} → ${saved.to.name}", { onRoute(saved) }, R.drawable.ic_star)
        }
        item(key = "plan") {
            ActionButton(
                spec, "Plan a trip", onPlanTrip, R.drawable.ic_search,
                colors = if (route == null) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
            )
        }
        item(key = "board") { ActionButton(spec, "Station board", onStationBoard, R.drawable.ic_train) }
        item(key = "settings") { ActionButton(spec, "Settings", onSettings, R.drawable.ic_settings) }
    }
}

/** "Then 4, 11, 19 min", leaving out trains more than 90 minutes away. */
private fun laterText(minutes: List<Int>): String? =
    minutes.filter { it <= 90 }.takeIf { it.isNotEmpty() }
        ?.joinToString(prefix = "Then ", postfix = if (minutes.last() > 0) " min" else "") { if (it <= 0) "now" else "$it" }
