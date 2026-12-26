package com.example.mumbailocalwo.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.Leg
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.departures.DeparturesScreen
import com.example.mumbailocalwo.presentation.departures.DirectionsScreen
import com.example.mumbailocalwo.presentation.home.HomeScreen
import com.example.mumbailocalwo.presentation.picker.StationPickerScreen
import com.example.mumbailocalwo.presentation.settings.SettingsScreen
import com.example.mumbailocalwo.presentation.theme.Late
import com.example.mumbailocalwo.presentation.theme.MumbaiLocalTheme
import com.example.mumbailocalwo.presentation.train.ConnectionArgs
import com.example.mumbailocalwo.presentation.train.ConnectionScreen
import com.example.mumbailocalwo.presentation.train.TrainScreen
import com.example.mumbailocalwo.presentation.update.UpdateScreen

private enum class Startup { LOADING, READY, NO_TIMETABLE }

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        ServiceTime.followSystemClock(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        ServiceTime.followSystemClock(this)
        super.onCreate(savedInstanceState)
        // The splash stays up while the timetable is unpacked on first launch.
        var loading = true
        splash.setKeepOnScreenCondition { loading }
        setContent {
            MumbaiLocalTheme {
                AppScaffold { App(onStarted = { loading = false }) }
            }
        }
    }
}

@Composable
private fun App(onStarted: () -> Unit) {
    val context = LocalContext.current
    var startup by remember { mutableStateOf(Startup.LOADING) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        val ready = TimetableRepository.getInstance(context).isReady()
        startup = if (ready) Startup.READY else Startup.NO_TIMETABLE
        onStarted()
    }

    when (startup) {
        Startup.LOADING -> Unit
        Startup.READY -> Navigation()
        Startup.NO_TIMETABLE -> NoTimetable(onInstalled = { attempt++ })
    }
}

@Composable
private fun NoTimetable(onInstalled: () -> Unit) {
    var downloading by remember { mutableStateOf(false) }
    if (downloading) {
        UpdateScreen(onDone = { downloading = false; onInstalled() })
        return
    }
    ListScreen { spec ->
        item {
            Message(
                R.drawable.ic_warning, "No timetable",
                "The timetable on this watch can't be read. Download it again to continue.", tint = Late
            )
        }
        item {
            ActionButton(
                spec, "Download", { downloading = true }, R.drawable.ic_download,
                colors = ButtonDefaults.buttonColors()
            )
        }
    }
}

@Composable
private fun Navigation() {
    val nav = rememberSwipeDismissableNavController()

    SwipeDismissableNavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onRoute = { nav.navigate("trip/${it.from.id}/${it.to.id}") },
                onPlanTrip = { nav.navigate("pick/from") },
                onStationBoard = { nav.navigate("pick/station") },
                onSettings = { nav.navigate("settings") }
            )
        }
        composable("pick/from") {
            StationPickerScreen("From", excludeId = null) { nav.navigate("pick/to/${it.id}") }
        }
        composable("pick/to/{from}") { entry ->
            val from = entry.int("from")
            StationPickerScreen("To", excludeId = from) { to ->
                nav.navigate("trip/$from/${to.id}") { popUpTo("home") }
            }
        }
        composable("trip/{from}/{to}") {
            DeparturesScreen(
                onJourney = { nav.open(it) },
                onReturnTrip = { from, to -> nav.navigate("trip/$from/$to") { popUpTo("home") } }
            )
        }
        composable("pick/station") {
            StationPickerScreen("Station board", excludeId = null) { nav.navigate("directions/${it.id}") }
        }
        composable("directions/{from}") { entry ->
            val from = entry.int("from")
            DirectionsScreen(from) { line, direction -> nav.navigate("board/$from/$line/$direction") }
        }
        composable("board/{from}/{line}/{direction}") {
            DeparturesScreen(onJourney = { nav.open(it) }, onReturnTrip = { _, _ -> })
        }
        composable("change/{from}/{via}/{to}/{first}/{second}") { entry ->
            ConnectionScreen(
                ConnectionArgs(
                    entry.int("from"), entry.int("via"), entry.int("to"), entry.int("first"), entry.int("second")
                ),
                onLeg = { nav.open(it) }
            )
        }
        composable("train/{train}/{from}/{to}") { TrainScreen() }
        composable("settings") { SettingsScreen(onUpdate = { nav.navigate("update") }) }
        composable("update") { UpdateScreen(onDone = { nav.popBackStack() }) }
    }
}

private fun NavBackStackEntry.int(name: String): Int = arguments?.getString(name)?.toIntOrNull() ?: 0

private fun NavController.open(leg: Leg) = navigate("train/${leg.train.id}/${leg.fromId}/${leg.toId}")

private fun NavController.open(journey: Journey) {
    if (journey.isDirect) {
        open(journey.first)
    } else {
        val (first, second) = journey.legs
        navigate("change/${first.fromId}/${first.toId}/${second.toId}/${first.train.id}/${second.train.id}")
    }
}
