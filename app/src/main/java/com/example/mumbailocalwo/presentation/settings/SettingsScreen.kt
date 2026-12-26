package com.example.mumbailocalwo.presentation.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.Header
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.fullWidth
import com.example.mumbailocalwo.tile.refreshGlances
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(onUpdate: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.getInstance(context) }
    var liveOn by remember { mutableStateOf(repo.preferences.autoLiveEnabled) }
    var confirmClear by remember { mutableStateOf(false) }
    val metadata by produceState(emptyMap<String, String>()) { value = repo.getTimetableMetadata() }
    val appVersion = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    val lastCheck = repo.preferences.lastUpdateCheckMillis

    ListScreen { spec ->
        item { Header(spec, "Settings") }
        item {
            SwitchButton(
                checked = liveOn,
                onCheckedChange = {
                    liveOn = it
                    repo.preferences.autoLiveEnabled = it
                },
                modifier = fullWidth(spec),
                transformation = SurfaceTransformation(spec),
                secondaryLabel = { Text("Loads automatically") },
                label = { Text("Live status") }
            )
        }
        item {
            ActionButton(
                spec, "Update timetable", onUpdate, R.drawable.ic_download,
                secondary = metadata["version"]?.let { "Dated ${formatVersion(it)}" }
            )
        }
        item {
            ActionButton(
                spec, "Clear history", { confirmClear = true }, R.drawable.ic_delete,
                secondary = "Routes and recents"
            )
        }
        item {
            val checked = if (lastCheck > 0) {
                Instant.ofEpochMilli(lastCheck).atZone(ServiceTime.ZONE).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            } else "never"
            Text(
                "${metadata["trainCount"] ?: "–"} trains, ${metadata["stationCount"] ?: "–"} stations\n" +
                    "Updates checked: $checked\nData from m-Indicator\nVersion $appVersion",
                Modifier.fillMaxWidth().padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    AlertDialog(
        visible = confirmClear,
        onDismissRequest = { confirmClear = false },
        icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
        title = { Text("Clear history?") },
        text = { Text("Removes your current route, saved routes and recent stations.") },
        confirmButton = {
            AlertDialogDefaults.ConfirmButton(onClick = {
                repo.preferences.clearHistory()
                refreshGlances(context)
                confirmClear = false
            })
        },
        dismissButton = { AlertDialogDefaults.DismissButton(onClick = { confirmClear = false }) }
    )
}

/** Timetable versions are dates such as 20261003. */
fun formatVersion(version: String): String = runCatching {
    LocalDate.parse(version, DateTimeFormatter.BASIC_ISO_DATE).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
}.getOrDefault(version)
