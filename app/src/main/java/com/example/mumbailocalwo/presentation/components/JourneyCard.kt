package com.example.mumbailocalwo.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.live.model.LiveStatus
import com.example.mumbailocalwo.presentation.theme.AirCon
import com.example.mumbailocalwo.presentation.theme.Cancelled
import com.example.mumbailocalwo.presentation.theme.Ladies
import com.example.mumbailocalwo.presentation.theme.Late
import com.example.mumbailocalwo.presentation.theme.OnTime
import com.example.mumbailocalwo.presentation.theme.tabular

/**
 * One trip in a list: when it leaves, how long you have, and what kind of train it is.
 *
 * @param minutesAway time until it leaves, or null for trains that have gone or run tomorrow
 * @param highlighted true for the next train
 * @param showDestination true on station boards, where trains go to different places
 */
@Composable
fun JourneyCard(
    journey: Journey,
    minutesAway: Int?,
    live: LiveStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    highlighted: Boolean = false,
    showDestination: Boolean = false,
    footer: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val muted = if (highlighted) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) colors.primaryContainer else colors.surfaceContainer,
            contentColor = colors.onSurface
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    Text(
                        ServiceTime.clock(journey.depart),
                        style = (if (highlighted) type.numeralExtraSmall else type.titleLarge).tabular,
                        modifier = Modifier.alignByBaseline()
                    )
                    ServiceTime.amPm(journey.depart)?.let {
                        Text(" $it", Modifier.alignByBaseline(), style = type.labelMedium, color = muted)
                    }
                }
                countdown(minutesAway)?.let {
                    Text(
                        it,
                        style = (if (highlighted) type.titleMedium else type.labelMedium).tabular,
                        color = if (highlighted) colors.primary else muted
                    )
                }
            }
            if (showDestination) {
                Text(journey.last.toName, style = type.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (journey.isDirect) {
                Text(
                    trainSummary(journey.first.train, journey.first.platform),
                    style = type.labelMedium,
                    color = muted,
                )
            } else {
                Text("Change at ${journey.first.toName}", style = type.labelMedium, color = muted)
            }
            if (!showDestination) {
                Text(
                    "Arrives ${ServiceTime.clock(journey.arrive)} · ${ServiceTime.duration(journey.duration)}",
                    style = type.labelSmall.tabular,
                    color = muted
                )
            }
            if (live != null) LiveText(live)
            if (journey.missesChange(live?.delayMinutes ?: 0)) {
                Text("You may miss the change", style = type.labelSmall, color = Late)
            }
            if (footer != null) Text(footer, style = type.labelSmall.tabular, color = muted)
        }
    }
}

/** "Fast · AC · PF 3", with the parts that affect which train you pick standing out. */
@Composable
fun trainSummary(train: Train, platform: String?): AnnotatedString {
    val strong = MaterialTheme.colorScheme.onSurface
    return buildAnnotatedString {
        if (train.isFast) {
            withStyle(SpanStyle(color = strong, fontWeight = FontWeight.Bold)) { append(train.trainTypeDisplay) }
        } else {
            append(train.trainTypeDisplay)
        }
        if (train.isAC) {
            append(" · ")
            withStyle(SpanStyle(color = AirCon, fontWeight = FontWeight.Bold)) { append("AC") }
        }
        platformText(platform)?.let { append(" · $it") }
        if (train.is15Car) append(" · 15 car")
        if (train.isLadiesSpecial) {
            append(" · ")
            withStyle(SpanStyle(color = Ladies)) { append("Ladies") }
        }
    }
}

@Composable
fun LiveText(status: LiveStatus, modifier: Modifier = Modifier) {
    val delay = status.delayMinutes
    val color = when {
        status.isCancelled -> Cancelled
        status.isCutShort -> Late
        delay == null -> MaterialTheme.colorScheme.onSurfaceVariant
        delay > 0 -> Late
        else -> OnTime
    }
    Text(
        status.summary,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** Turns the timetable's "PF5|6" into "PF 5/6". */
fun platformText(raw: String?): String? =
    raw?.removePrefix("PF")?.trim()?.takeIf { it.isNotEmpty() }?.let { "PF ${it.replace("|", "/")}" }

fun doorText(side: String?): String? = when (side) {
    "L" -> "Doors on left"
    "R" -> "Doors on right"
    "B" -> "Doors both sides"
    else -> null
}

fun countdown(minutesAway: Int?): String? = when {
    minutesAway == null || minutesAway > 3 * 60 -> null
    minutesAway <= 0 -> "Now"
    else -> ServiceTime.duration(minutesAway)
}
