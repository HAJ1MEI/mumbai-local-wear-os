package com.example.mumbailocalwo.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.example.mumbailocalwo.presentation.theme.lineColor

/**
 * The scrolling list every screen is built on. Handles round-screen padding, the scroll indicator,
 * rotating bezel input and the shrink effect at the top and bottom edges.
 */
@Composable
fun ListScreen(
    state: TransformingLazyColumnState = rememberTransformingLazyColumnState(),
    spacing: Dp = 4.dp,
    content: TransformingLazyColumnScope.(TransformationSpec) -> Unit
) {
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = state) { padding ->
        TransformingLazyColumn(
            state = state,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(spacing),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) { content(spec) }
    }
}

@Composable
fun TransformingLazyColumnItemScope.fullWidth(spec: TransformationSpec): Modifier =
    Modifier.fillMaxWidth().transformedHeight(this, spec)

/** For rows without a card or button: shrinks and fades them as they reach the round edge. */
@Composable
fun TransformingLazyColumnItemScope.edgeFade(spec: TransformationSpec): Modifier =
    Modifier.transformedHeight(this, spec).graphicsLayer {
        with(spec) { applyContainerTransformation(scrollProgress) }
    }

@Composable
fun TransformingLazyColumnItemScope.Header(spec: TransformationSpec, text: String) {
    ListHeader(modifier = fullWidth(spec), transformation = SurfaceTransformation(spec)) {
        Text(text, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A full-width button with an optional icon and second line. */
@Composable
fun TransformingLazyColumnItemScope.ActionButton(
    spec: TransformationSpec,
    label: String,
    onClick: () -> Unit,
    @DrawableRes icon: Int? = null,
    secondary: String? = null,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
) {
    Button(
        onClick = onClick,
        modifier = fullWidth(spec),
        transformation = SurfaceTransformation(spec),
        colors = colors,
        icon = icon?.let { { Icon(painterResource(it), contentDescription = null) } },
        secondaryLabel = secondary?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        label = {
            val alone = icon == null && secondary == null
            Text(
                label,
                modifier = if (alone) Modifier.fillMaxWidth() else Modifier,
                textAlign = if (alone) TextAlign.Center else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

/** Dots showing which railway lines serve a station. */
@Composable
fun LineDots(lineCodes: List<String>, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        lineCodes.forEach { Dot(lineColor(it), size) }
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).background(color, CircleShape))
}

/** An icon, a title and an explanation, for empty states inside a list. */
@Composable
fun Message(
    @DrawableRes icon: Int,
    title: String,
    detail: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (detail != null) {
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Keeps a list at the top while its contents change, until the user scrolls. Without this, a late
 * train that live data adds above the first row would push the list down.
 */
@Composable
fun StayAtTop(state: TransformingLazyColumnState, contents: Any?) {
    var userScrolled by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { if (it && !settling) userScrolled = true }
    }
    LaunchedEffect(contents) {
        if (!userScrolled) {
            settling = true
            try {
                state.scrollToItem(0)
            } finally {
                settling = false
            }
        }
    }
}
