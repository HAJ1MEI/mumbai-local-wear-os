package com.example.mumbailocalwo.domain

/** A train ride between two stations, reduced to what connection planning needs. */
data class Hop(
    val trainId: Int,
    val stationId: Int, // the interchange end of the ride
    val depart: Int,
    val arrive: Int,
)

data class Connection(val first: Hop, val second: Hop)

/** Finds the best one-change trips across every station two sets of trains have in common. */
object ConnectionPlanner {
    const val MIN_TRANSFER = 5

    /**
     * @param feeders rides from the origin to possible interchange stations
     * @param onward rides from possible interchange stations to the destination
     * @param rank higher is a better place to change trains; only breaks ties on arrival time
     */
    fun plan(feeders: List<Hop>, onward: List<Hop>, rank: (stationId: Int) -> Int): List<Connection> {
        val onwardByStation = onward.groupBy { it.stationId }.mapValues { (_, hops) -> BestOnward(hops) }

        val better = compareBy<Connection> { it.second.arrive }
            .thenByDescending { rank(it.first.stationId) }
            .thenByDescending { it.second.depart - it.first.arrive }

        val bestPerTrain = feeders.groupBy { it.trainId }.values.mapNotNull { rides ->
            rides.mapNotNull { ride ->
                onwardByStation[ride.stationId]
                    ?.departingFrom(ride.arrive + MIN_TRANSFER)
                    ?.takeIf { it.trainId != ride.trainId }
                    ?.let { Connection(ride, it) }
            }.minWithOrNull(better)
        }

        // Drop trips that leave earlier than another one without arriving any sooner.
        val kept = ArrayList<Connection>()
        var earliestArrival = Int.MAX_VALUE
        for (c in bestPerTrain.sortedWith(compareByDescending<Connection> { it.first.depart }.then(better))) {
            if (c.second.arrive < earliestArrival) {
                kept += c
                earliestArrival = c.second.arrive
            }
        }
        return kept.asReversed()
    }

    /** Answers "leaving here at or after t, which train reaches the destination first?" */
    private class BestOnward(hops: List<Hop>) {
        private val sorted = hops.sortedBy { it.depart }
        private val best = arrayOfNulls<Hop>(sorted.size).also { best ->
            for (i in sorted.indices.reversed()) {
                val next = best.getOrNull(i + 1)
                best[i] = if (next == null || sorted[i].arrive < next.arrive) sorted[i] else next
            }
        }

        fun departingFrom(minute: Int): Hop? {
            val i = sorted.binarySearch { if (it.depart < minute) -1 else 1 }
            return best.getOrNull(-i - 1)
        }
    }
}
