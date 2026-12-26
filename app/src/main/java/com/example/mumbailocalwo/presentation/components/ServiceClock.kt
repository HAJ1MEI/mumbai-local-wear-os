package com.example.mumbailocalwo.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.mumbailocalwo.domain.ServiceNow
import kotlinx.coroutines.delay

/** The current service time. Updates on each new minute while the screen is visible. */
@Composable
fun rememberServiceNow(): State<ServiceNow> {
    val now = remember { mutableStateOf(ServiceNow.of()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now.value = ServiceNow.of()
                delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
            }
        }
    }
    return now
}
