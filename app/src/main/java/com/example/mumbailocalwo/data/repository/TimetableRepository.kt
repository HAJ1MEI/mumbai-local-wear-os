package com.example.mumbailocalwo.data.repository

import android.content.Context
import com.example.mumbailocalwo.data.db.StationDao
import com.example.mumbailocalwo.data.db.TimetableDatabase
import com.example.mumbailocalwo.data.db.TrainDao
import com.example.mumbailocalwo.data.model.Route
import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.model.StationDirectionOption
import com.example.mumbailocalwo.data.model.StopEvent
import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.data.prefs.AppPreferences
import com.example.mumbailocalwo.domain.ConnectionPlanner
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.Leg
import com.example.mumbailocalwo.live.LiveClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek

/** Single entry point for timetable data, live status and preferences. Queries run on IO. */
class TimetableRepository private constructor(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: TimetableRepository? = null

        fun getInstance(context: Context): TimetableRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: TimetableRepository(context.applicationContext).also { INSTANCE = it }
            }

        /** Below this many direct trains a day, trips with a change are offered as well. */
        private const val FEW_DIRECT_TRAINS = 15
    }

    private val database = TimetableDatabase.getInstance(context)
    private val stationDao = StationDao { database.getReadableDatabase() }
    private val trainDao = TrainDao { database.getReadableDatabase() }

    val preferences = AppPreferences(context)
    val liveClient = LiveClient(context)

    /** Changes when a timetable is installed. Train ids from an older one must not be reused. */
    val timetableGeneration: Int get() = database.generation

    // Stations rarely change, so they are read once per installed timetable.
    @Volatile
    private var stationCache: Pair<Int, List<Station>>? = null

    /** True when a usable timetable is installed. */
    suspend fun isReady(): Boolean = io {
        runCatching { trainDao.getTimetableMetadata().isNotEmpty() && stations().isNotEmpty() }.getOrDefault(false)
    }

    // ---- Stations ----

    suspend fun getAllStations(): List<Station> = io { stations() }

    suspend fun getStation(id: Int): Station? = io { stations().find { it.id == id } }

    suspend fun getRecentStations(): List<Station> = io {
        preferences.recentStationCodes.mapNotNull(::stationByCode)
    }

    suspend fun getStationDirections(stationId: Int): List<StationDirectionOption> =
        io { stationDao.getStationDirections(stationId) }

    // ---- Routes ----

    suspend fun getCurrentRoute(): Route? = io {
        preferences.takeOldRouteIds()?.let { (fromId, toId) ->
            val from = stations().find { it.id == fromId }
            val to = stations().find { it.id == toId }
            if (from != null && to != null && preferences.routeCodes == null) {
                preferences.routeCodes = from.code to to.code
            }
        }
        preferences.routeCodes?.toRoute()
    }

    suspend fun getSavedRoutes(): List<Route> = io { preferences.savedRouteCodes.mapNotNull { it.toRoute() } }

    fun setCurrentRoute(route: Route) {
        preferences.routeCodes = route.codes()
    }

    fun setSaved(route: Route, saved: Boolean) {
        val others = preferences.savedRouteCodes - route.codes()
        preferences.savedRouteCodes = if (saved) listOf(route.codes()) + others else others
    }

    // ---- Trains ----

    /** All trips on [day] in departure order. Adds trips with one change when direct trains are scarce. */
    suspend fun getJourneys(from: Station, to: Station, day: DayOfWeek): List<Journey> = io {
        val direct = trainDao.getDirectLegs(from, to, day).map { Journey(listOf(it)) }
        if (direct.size >= FEW_DIRECT_TRAINS) direct
        else (direct + getConnections(from, to, day, direct)).sortedBy { it.depart }
    }

    private fun getConnections(from: Station, to: Station, day: DayOfWeek, direct: List<Journey>): List<Journey> {
        val byId = stations().associateBy { it.id }
        val connections = ConnectionPlanner.plan(
            feeders = trainDao.getRidesFrom(from.id, day),
            onward = trainDao.getRidesTo(to.id, day),
            rank = { id -> interchangeRank(byId[id]) }
        )
        return connections
            // Skip changes when a direct train leaves no earlier and arrives no later.
            .filter { c -> direct.none { it.depart >= c.first.depart && it.arrive <= c.second.arrive } }
            .mapNotNull { c ->
                val via = byId[c.first.stationId] ?: return@mapNotNull null
                val first = trainDao.getLeg(c.first.trainId, from, via) ?: return@mapNotNull null
                val second = trainDao.getLeg(c.second.trainId, via, to) ?: return@mapNotNull null
                // The onward train may leave after midnight; keep its time on the same scale.
                Journey(listOf(first, second.copy(depart = c.second.depart, arrive = c.second.arrive)))
            }
    }

    private fun interchangeRank(station: Station?): Int = when (station?.code) {
        null -> 0
        "DADAR", "KURLA", "THANE", "ANDHERI", "KALYAN", "BANDRA" -> 10 + station.lineCodes.size
        else -> station.lineCodes.size
    }

    suspend fun getBoard(station: Station, lineCode: String, direction: String, day: DayOfWeek): List<Journey> =
        io { trainDao.getBoardLegs(station, lineCode, direction, day).map { Journey(listOf(it)) } }

    suspend fun getLeg(trainId: Int, from: Station, to: Station): Leg? = io { trainDao.getLeg(trainId, from, to) }

    suspend fun getTrainById(trainId: Int): Train? = io { trainDao.getTrainById(trainId) }

    suspend fun getTrainStops(trainId: Int): List<StopEvent> = io { trainDao.getTrainStops(trainId) }

    suspend fun getTimetableMetadata(): Map<String, String> = io { trainDao.getTimetableMetadata() }

    // ---- Internals ----

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun stations(): List<Station> {
        val generation = database.generation
        stationCache?.let { (cachedFor, stations) -> if (cachedFor == generation) return stations }
        return stationDao.getAllStations().also { if (it.isNotEmpty()) stationCache = generation to it }
    }

    private fun stationByCode(code: String) = stations().find { it.code == code }

    private fun Route.codes() = from.code to to.code

    private fun Pair<String, String>.toRoute(): Route? {
        return Route(stationByCode(first) ?: return null, stationByCode(second) ?: return null)
    }
}
