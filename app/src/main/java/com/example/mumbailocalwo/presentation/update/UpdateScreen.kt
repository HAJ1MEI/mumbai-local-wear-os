package com.example.mumbailocalwo.presentation.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CircularProgressIndicatorDefaults
import com.example.mumbailocalwo.R
import com.example.mumbailocalwo.presentation.components.ActionButton
import com.example.mumbailocalwo.presentation.components.ListScreen
import com.example.mumbailocalwo.presentation.components.Message
import com.example.mumbailocalwo.presentation.settings.formatVersion
import com.example.mumbailocalwo.presentation.theme.Late
import com.example.mumbailocalwo.presentation.theme.OnTime
import com.example.mumbailocalwo.tile.refreshGlances
import com.example.mumbailocalwo.update.UpdateManager
import com.example.mumbailocalwo.update.UpdateState
import kotlinx.coroutines.launch
import java.util.Locale

/** Checks for a newer timetable and installs it. */
@Composable
fun UpdateScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { UpdateManager.getInstance(context) }
    val state by manager.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { manager.checkForUpdatesAndApply() }
    LaunchedEffect(state) { if (state is UpdateState.Success) refreshGlances(context) }
    DisposableEffect(Unit) { onDispose { manager.resetState() } }

    when (val s = state) {
        is UpdateState.Success ->
            Outcome(R.drawable.ic_check, "Timetable updated", "Dated ${formatVersion(s.version)}", onDone)
        is UpdateState.UpToDate ->
            Outcome(R.drawable.ic_check, "Up to date", "Timetable dated ${formatVersion(s.currentVersion)}", onDone)
        is UpdateState.NoNetwork ->
            Outcome(
                R.drawable.ic_warning, "Couldn't check", "Connect to the internet and try again. Your timetable still works.",
                onDone, onRetry = { scope.launch { manager.checkForUpdatesAndApply() } }
            )
        is UpdateState.Error ->
            Outcome(
                R.drawable.ic_warning, "Update failed", "${s.message}\nYour current timetable is unchanged.",
                onDone, onRetry = { scope.launch { manager.checkForUpdatesAndApply() } }
            )
        is UpdateState.Downloading -> Working(
            "Downloading",
            String.format(Locale.ROOT, "%.1f of %.1f MB", s.bytesDownloaded / 1048576f, s.totalBytes / 1048576f),
            progress = s.progressPercent / 100f
        )
        is UpdateState.UpdateFound -> Working("Update found", formatVersion(s.newVersion))
        UpdateState.Validating, UpdateState.Swapping -> Working("Installing")
        UpdateState.Idle, UpdateState.Checking -> Working("Checking")
    }
}

@Composable
private fun Working(title: String, detail: String? = null, progress: Float? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ring = Modifier.fillMaxSize().padding(CircularProgressIndicatorDefaults.FullScreenPadding)
        val current by rememberUpdatedState(progress ?: 0f)
        if (progress != null) CircularProgressIndicator(progress = { current }, modifier = ring)
        else CircularProgressIndicator(modifier = ring)
        Message(R.drawable.ic_download, title, detail)
    }
}

@Composable
private fun Outcome(icon: Int, title: String, detail: String, onDone: () -> Unit, onRetry: (() -> Unit)? = null) {
    ListScreen(spacing = 6.dp) { spec ->
        item { Message(icon, title, detail, tint = if (onRetry == null) OnTime else Late) }
        if (onRetry != null) {
            item { ActionButton(spec, "Try again", onRetry, R.drawable.ic_refresh, colors = ButtonDefaults.buttonColors()) }
            item { ActionButton(spec, "Close", onDone) }
        } else {
            item { ActionButton(spec, "Done", onDone, colors = ButtonDefaults.buttonColors()) }
        }
    }
}
