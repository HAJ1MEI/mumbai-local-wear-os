package com.example.mumbailocalwo.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.TimelineEntry
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.presentation.MainActivity
import com.example.mumbailocalwo.tile.Glance
import com.example.mumbailocalwo.tile.GlanceTrip
import com.example.mumbailocalwo.tile.loadGlance
import java.time.Instant

/** Puts the next departure on the last route viewed onto the watch face. */
class NextTrainComplicationService : SuspendingTimelineComplicationDataSourceService() {

    private companion object {
        const val TIMELINE_ENTRIES = 12
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        build(type, time = "08:42", kind = "Fast", destination = "Dadar")

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline? {
        val type = request.complicationType
        val glance = loadGlance(applicationContext)
        val next = glance?.trips?.firstOrNull()
            ?: return ComplicationDataTimeline(
                build(type, "--:--", "Train", null) ?: NoDataComplicationData(), emptyList()
            )

        // One entry per departure, so the watch face moves on without waking the app.
        var start = Instant.now()
        val entries = glance.trips.take(TIMELINE_ENTRIES).mapNotNull { trip ->
            val end = trip.departsAt.plusSeconds(60)
            if (!end.isAfter(start)) return@mapNotNull null
            val data = build(type, glance, trip) ?: return@mapNotNull null
            TimelineEntry(TimeInterval(start, end), data).also { start = end }
        }
        return ComplicationDataTimeline(build(type, glance, next) ?: NoDataComplicationData(), entries)
    }

    private fun build(type: ComplicationType, glance: Glance, trip: GlanceTrip) = build(
        type,
        time = ServiceTime.clock(trip.journey.depart),
        kind = trip.journey.first.train.trainTypeDisplay,
        destination = glance.route.to.name
    )

    private fun build(type: ComplicationType, time: String, kind: String, destination: String?): ComplicationData? {
        fun text(value: String) = PlainComplicationText.Builder(value).build()
        val description = text(if (destination == null) "Next train: no trip set" else "Next train to $destination, $kind, $time")
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(text(time), description)
                .setTitle(text(kind))
                .setTapAction(openApp())
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(text("$time $kind"), description)
                .setTitle(text(if (destination == null) "Mumbai Local" else "To $destination"))
                .setTapAction(openApp())
                .build()
            else -> null
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
