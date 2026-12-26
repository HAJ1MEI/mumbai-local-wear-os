package com.example.mumbailocalwo.tile

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.TimeInterval
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.TimelineBuilders.TimelineEntry
import androidx.wear.protolayout.LayoutElementBuilders.Layout
import androidx.wear.protolayout.material3.ColorScheme
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.types.argb
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.MainActivity
import com.example.mumbailocalwo.presentation.components.platformText
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val RESOURCES_VERSION = "1"
private const val TIMELINE_ENTRIES = 12

/** Shows the next three trains on the last route viewed. */
class NextTrainTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onTileRequest(request: RequestBuilders.TileRequest): ListenableFuture<Tile> {
        val future = SettableFuture.create<Tile>()
        scope.launch {
            try {
                future.set(tile(this@NextTrainTileService, request.deviceConfiguration, loadGlance(applicationContext)))
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    override fun onTileResourcesRequest(request: RequestBuilders.ResourcesRequest): ListenableFuture<Resources> =
        Futures.immediateFuture(Resources.Builder().setVersion(RESOURCES_VERSION).build())

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

private fun tile(context: Context, device: DeviceParameters, glance: Glance?): Tile {
    val timeline = Timeline.Builder()
    val trips = glance?.trips.orEmpty()
    if (glance == null || trips.isEmpty()) {
        timeline.addTimelineEntry(entry(emptyLayout(context, device)))
    } else {
        // One layout per departure, so the tile moves on by itself as trains leave.
        var start = 0L
        for (i in 0 until minOf(TIMELINE_ENTRIES, trips.size)) {
            val end = trips[i].departsAt.toEpochMilli() + 60_000L
            if (end <= start) continue // leaves in the same minute as the one before
            timeline.addTimelineEntry(entry(trainsLayout(context, device, glance, trips.drop(i).take(3)), start, end))
            start = end
        }
    }
    return Tile.Builder()
        .setResourcesVersion(RESOURCES_VERSION)
        .setFreshnessIntervalMillis(30 * 60_000L)
        .setTileTimeline(timeline.build())
        .build()
}

private fun entry(root: LayoutElement, start: Long? = null, end: Long? = null): TimelineEntry {
    val builder = TimelineEntry.Builder().setLayout(Layout.fromLayoutElement(root))
    if (start != null && end != null) {
        builder.setValidity(TimeInterval.Builder().setStartMillis(start).setEndMillis(end).build())
    }
    return builder.build()
}

private val TileColors = ColorScheme(
    primary = 0xFFFFC14D.toInt().argb,
    onPrimary = 0xFF241900.toInt().argb,
    onSurface = 0xFFF3F1EC.toInt().argb,
    onSurfaceVariant = 0xFFB9B6AF.toInt().argb,
)

private fun openApp(context: Context): Clickable = Clickable.Builder()
    .setId("open")
    .setOnClick(
        ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(context.packageName)
                    .setClassName(MainActivity::class.java.name)
                    .build()
            )
            .build()
    )
    .build()

private fun trainsLayout(
    context: Context,
    device: DeviceParameters,
    glance: Glance,
    trips: List<GlanceTrip>
): LayoutElement = materialScope(context, device, allowDynamicTheme = false, defaultColorScheme = TileColors) {
    val next = trips.first().journey
    val detail = if (next.isDirect) {
        listOfNotNull(
            next.first.train.trainTypeDisplay,
            "AC".takeIf { next.first.train.isAC },
            platformText(next.first.platform)
        ).joinToString(" · ")
    } else "Change at ${next.first.toName}"

    primaryLayout(
        titleSlot = { text("To ${glance.route.to.name}".layoutString, maxLines = 1) },
        mainSlot = {
            LayoutElementBuilders.Column.Builder()
                .addContent(
                    text(
                        ServiceTime.clock(next.depart).layoutString,
                        typography = Typography.NUMERAL_MEDIUM,
                        color = colorScheme.primary
                    )
                )
                .addContent(text(detail.layoutString, typography = Typography.BODY_MEDIUM, color = colorScheme.onSurface))
                .apply {
                    val later = trips.drop(1).joinToString("   ") { ServiceTime.clock(it.journey.depart) }
                    if (later.isNotEmpty()) {
                        addContent(
                            text(
                                later.layoutString,
                                typography = Typography.BODY_MEDIUM,
                                color = colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                .build()
        },
        bottomSlot = {
            textEdgeButton(onClick = openApp(context)) { text("All trains".layoutString) }
        },
        onClick = openApp(context)
    )
}

private fun emptyLayout(context: Context, device: DeviceParameters): LayoutElement =
    materialScope(context, device, allowDynamicTheme = false, defaultColorScheme = TileColors) {
        primaryLayout(
            titleSlot = { text("Mumbai Local".layoutString) },
            mainSlot = {
                text("Pick a trip to see its next trains here".layoutString, typography = Typography.BODY_LARGE, maxLines = 3)
            },
            bottomSlot = { textEdgeButton(onClick = openApp(context)) { text("Plan a trip".layoutString) } }
        )
    }
