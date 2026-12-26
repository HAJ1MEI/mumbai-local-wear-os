package com.example.mumbailocalwo.presentation.picker

import android.app.RemoteInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextButtonDefaults
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.input.RemoteInputIntentHelper
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.searchStations
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.LineDots
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.components.fullWidth
import kotlinx.coroutines.launch

private const val INPUT_KEY = "station"
private const val LETTERS_PER_ROW = 3

/** Choose a station by search, from recent ones, or by jumping to a letter. */
@Composable
fun StationPickerScreen(title: String, excludeId: Int?, onPicked: (Station) -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val listState = rememberTransformingLazyColumnState()
    var query by rememberSaveable { mutableStateOf("") }
    var showLetters by remember { mutableStateOf(false) }

    val stations by produceState<List<Station>?>(null) {
        value = repo.getAllStations().filter { it.id != excludeId }
    }
    val recents by produceState<List<Station>?>(null) {
        value = repo.getRecentStations().filter { it.id != excludeId }
    }

    val input = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        RemoteInput.getResultsFromIntent(result.data)?.getCharSequence(INPUT_KEY)?.let { query = it.toString().trim() }
    }

    fun pick(station: Station) {
        repo.preferences.addRecentStation(station.code)
        onPicked(station)
    }

    val all = stations ?: return
    val recent = recents ?: return
    val results = remember(all, query) { searchStations(all, query) }
    // Rows above the A–Z list: title, search, letters, then recents with two headings.
    val firstStationRow = 3 + if (recent.isEmpty()) 0 else recent.size + 2

    ListScreen(state = listState) { spec ->
        item(key = "title") { Header(spec, title) }
        item(key = "search") {
            ActionButton(
                spec,
                label = query.ifEmpty { "Search" },
                onClick = { input.launch(searchIntent()) },
                icon = R.drawable.ic_search,
                colors = ButtonDefaults.buttonColors()
            )
        }
        if (query.isNotEmpty()) {
            if (results.isEmpty()) {
                item(key = "none") { Message(R.drawable.ic_search, "No station found", "Try a shorter name.") }
            }
            items(results, key = { it.id }) { StationRow(spec, it) { pick(it) } }
            item(key = "clear") { ActionButton(spec, "Show all stations", { query = "" }) }
        } else {
            item(key = "letters") { ActionButton(spec, "Jump to letter", { showLetters = true }) }
            if (recent.isNotEmpty()) {
                item(key = "recent") { Header(spec, "Recent") }
                items(recent, key = { "recent-${it.id}" }) { StationRow(spec, it) { pick(it) } }
                item(key = "all") { Header(spec, "All stations") }
            }
            items(all, key = { it.id }) { StationRow(spec, it) { pick(it) } }
        }
    }

    Dialog(visible = showLetters, onDismissRequest = { showLetters = false }) {
        LetterGrid(all) { letter ->
            showLetters = false
            scope.launch {
                listState.scrollToItem(firstStationRow + all.indexOfFirst { it.name.first() == letter })
            }
        }
    }
}

private fun searchIntent() = RemoteInputIntentHelper.createActionRemoteInputIntent().also { intent ->
    val remoteInput = RemoteInput.Builder(INPUT_KEY).setLabel("Station name").build()
    RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(remoteInput))
}

@Composable
private fun TransformingLazyColumnItemScope.StationRow(
    spec: TransformationSpec,
    station: Station,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = fullWidth(spec),
        transformation = SurfaceTransformation(spec),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(station.name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            LineDots(station.lineCodes)
        }
    }
}

@Composable
private fun LetterGrid(stations: List<Station>, onLetter: (Char) -> Unit) {
    val rows = remember(stations) { stations.map { it.name.first() }.distinct().chunked(LETTERS_PER_ROW) }
    ListScreen { _ ->
        items(rows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                row.forEach { letter ->
                    TextButton(
                        onClick = { onLetter(letter) },
                        colors = TextButtonDefaults.filledTonalTextButtonColors(),
                        modifier = Modifier.weight(1f, fill = false)
                    ) { Text(letter.toString(), style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}
