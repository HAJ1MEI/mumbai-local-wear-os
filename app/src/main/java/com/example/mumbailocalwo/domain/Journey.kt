package com.example.mumbailocalwo.domain

import com.example.mumbailocalwo.data.model.Train

/** One ride on one train. Times are service minutes (see [ServiceTime]). */
data class Leg(
    val train: Train,
    val fromId: Int,
    val fromName: String,
    val toId: Int,
    val toName: String,
    val depart: Int,
    val arrive: Int,
    val platform: String?,
    val alightPlatform: String? = null,
    val alightDoor: String? = null,
)

/** A trip from origin to destination: one leg when direct, two with a change. */
data class Journey(val legs: List<Leg>) {
    val first: Leg get() = legs.first()
    val last: Leg get() = legs.last()
    val depart: Int get() = first.depart
    val arrive: Int get() = last.arrive
    val duration: Int get() = arrive - depart
    val isDirect: Boolean get() = legs.size == 1
    val key: String get() = legs.joinToString("-") { "${it.train.id}@${it.fromId}" }

    /** True when a first train running [delay] minutes late leaves too little time to change. */
    fun missesChange(delay: Int): Boolean =
        !isDirect && delay > 0 && first.arrive + delay + ConnectionPlanner.MIN_TRANSFER > last.depart
}

/** Trains split around the current moment. */
data class Departures(val upcoming: List<Journey>, val earlier: List<Journey>)

/**
 * Splits [journeys] at [minute]. A train reported late stays upcoming until its expected departure,
 * because it can still be caught, and upcoming trains are ordered by when they should really leave.
 * Trains for which [hasLeft] is true are gone, whatever the timetable says.
 */
fun splitAt(
    journeys: List<Journey>,
    minute: Int,
    hasLeft: (Journey) -> Boolean = { false },
    delayOf: (Train) -> Int = { 0 }
): Departures {
    fun expected(journey: Journey) = journey.depart + delayOf(journey.first.train).coerceAtLeast(0)
    val (upcoming, earlier) = journeys.partition { expected(it) >= minute && !hasLeft(it) }
    return Departures(upcoming.sortedBy(::expected), earlier)
}
