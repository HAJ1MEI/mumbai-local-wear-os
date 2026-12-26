package com.example.mumbailocalwo.tile

import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.example.mumbailocalwo.complication.NextTrainComplicationService
import com.example.mumbailocalwo.data.model.Route
import com.example.mumbailocalwo.data.repository.TimetableRepository
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.ServiceNow
import com.example.mumbailocalwo.domain.ServiceTime
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** A trip with the real moment it leaves. */
data class GlanceTrip(val journey: Journey, val departsAt: Instant)

/** What the tile and complication show: the last route viewed and its next trains. */
data class Glance(val route: Route, val trips: List<GlanceTrip>)

private const val TRIP_COUNT = 24

suspend fun loadGlance(context: Context): Glance? {
    ServiceTime.followSystemClock(context)
    val repo = TimetableRepository.getInstance(context)
    val route = repo.getCurrentRoute() ?: return null
    val clock = ZonedDateTime.now(ServiceTime.ZONE)
    val now = ServiceNow.of(clock)
    val minuteStart = clock.truncatedTo(ChronoUnit.MINUTES).toInstant()

    fun List<Journey>.from(offset: Int) = map {
        GlanceTrip(it, minuteStart.plusSeconds(60L * (it.depart + offset - now.minute)))
    }

    val today = repo.getJourneys(route.from, route.to, now.day).filter { it.depart >= now.minute }.from(0)
    val trips = if (today.size >= TRIP_COUNT) today
    else today + repo.getJourneys(route.from, route.to, now.day.plus(1)).from(24 * 60)
    return Glance(route, trips.take(TRIP_COUNT))
}

/** Redraws the tile and complication after the route or timetable changes. */
fun refreshGlances(context: Context) {
    TileService.getUpdater(context).requestUpdate(NextTrainTileService::class.java)
    ComplicationDataSourceUpdateRequester
        .create(context, ComponentName(context, NextTrainComplicationService::class.java))
        .requestUpdateAll()
}
