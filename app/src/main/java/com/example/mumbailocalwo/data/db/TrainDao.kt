package com.example.mumbailocalwo.data.db

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.model.StopEvent
import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.domain.Hop
import com.example.mumbailocalwo.domain.Leg
import com.example.mumbailocalwo.domain.ServiceTime
import java.time.DayOfWeek

/** Train and stop queries. All times returned are service minutes. */
class TrainDao(private val db: () -> SQLiteDatabase?) {

    private companion object {
        const val TRAIN_COLUMNS = """
            t.id, t.train_number, t.train_name, t.line, t.line_code, t.direction,
            t.source_station_id, t.dest_station_id, t.train_type, t.is_ac, t.is_15_car,
            t.is_ladies_special, t.operating_days, t.departure_time, t.arrival_time,
            t.departure_minutes, t.arrival_minutes, t.stops_count,
            src.name AS source_name, dst.name AS dest_name"""
        const val TRAIN_TABLES = """
            trains t
            LEFT JOIN stations src ON src.id = t.source_station_id
            LEFT JOIN stations dst ON dst.id = t.dest_station_id"""
    }

    /** Direct rides from one station to another on [day], in departure order. */
    fun getDirectLegs(from: Station, to: Station, day: DayOfWeek): List<Leg> {
        val sql = """
            SELECT $TRAIN_COLUMNS,
              a.minutes_from_midnight AS dep, b.minutes_from_midnight AS arr,
              a.platform AS from_pf, b.platform AS to_pf, b.door_side AS to_door
            FROM $TRAIN_TABLES
            JOIN stop_events a ON a.train_id = t.id
            JOIN stop_events b ON b.train_id = t.id AND b.sequence > a.sequence
            WHERE a.station_id = ? AND b.station_id = ? AND t.operating_days LIKE ?
        """.trimIndent()
        return query(sql, from.id, to.id, day.like()) { cursor ->
            cursor.toLeg(from.id, from.name, to.id, to.name)
        }.sortedWith(compareBy({ it.depart }, { it.arrive }))
    }

    /** Trains leaving a station on one line and direction on [day], each ridden to its terminus. */
    fun getBoardLegs(station: Station, lineCode: String, direction: String, day: DayOfWeek): List<Leg> {
        val sql = """
            SELECT $TRAIN_COLUMNS,
              a.minutes_from_midnight AS dep, t.arrival_minutes AS arr,
              a.platform AS from_pf, NULL AS to_pf, NULL AS to_door
            FROM $TRAIN_TABLES
            JOIN stop_events a ON a.train_id = t.id
            WHERE a.station_id = ? AND t.line_code = ? AND t.direction = ?
              AND a.sequence < t.stops_count - 1 AND t.operating_days LIKE ?
        """.trimIndent()
        return query(sql, station.id, lineCode, direction, day.like()) { cursor ->
            val train = cursor.toTrain()
            cursor.toLeg(station.id, station.name, train.destStationId, train.destStationName.orEmpty())
        }.sortedBy { it.depart }
    }

    /** Every later stop reachable without changing from [stationId]. */
    fun getRidesFrom(stationId: Int, day: DayOfWeek): List<Hop> = getHops(
        "a.station_id = ?", "b.station_id", stationId, day
    )

    /** Every earlier stop from which [stationId] is reachable without changing. */
    fun getRidesTo(stationId: Int, day: DayOfWeek): List<Hop> = getHops(
        "b.station_id = ?", "a.station_id", stationId, day
    )

    private fun getHops(where: String, otherEnd: String, stationId: Int, day: DayOfWeek): List<Hop> {
        val sql = """
            SELECT a.train_id, $otherEnd, a.minutes_from_midnight, b.minutes_from_midnight
            FROM stop_events a
            JOIN stop_events b ON b.train_id = a.train_id AND b.sequence > a.sequence
            JOIN trains t ON t.id = a.train_id
            WHERE $where AND t.operating_days LIKE ?
        """.trimIndent()
        return query(sql, stationId, day.like()) { cursor ->
            val depart = ServiceTime.normalise(cursor.getInt(2))
            Hop(cursor.getInt(0), cursor.getInt(1), depart, ServiceTime.after(depart, cursor.getInt(3)))
        }
    }

    /** One train between two of its stops, or null if it does not run that way. */
    fun getLeg(trainId: Int, from: Station, to: Station): Leg? {
        val sql = """
            SELECT $TRAIN_COLUMNS,
              a.minutes_from_midnight AS dep, b.minutes_from_midnight AS arr,
              a.platform AS from_pf, b.platform AS to_pf, b.door_side AS to_door
            FROM $TRAIN_TABLES
            JOIN stop_events a ON a.train_id = t.id
            JOIN stop_events b ON b.train_id = t.id AND b.sequence > a.sequence
            WHERE t.id = ? AND a.station_id = ? AND b.station_id = ?
        """.trimIndent()
        return query(sql, trainId, from.id, to.id) { it.toLeg(from.id, from.name, to.id, to.name) }.firstOrNull()
    }

    fun getTrainById(trainId: Int): Train? =
        query("SELECT $TRAIN_COLUMNS FROM $TRAIN_TABLES WHERE t.id = ?", trainId) { it.toTrain() }.firstOrNull()

    fun getTrainStops(trainId: Int): List<StopEvent> {
        val sql = """
            SELECT se.station_id, s.code, s.name, se.minutes_from_midnight, se.platform, se.door_side
            FROM stop_events se
            JOIN stations s ON s.id = se.station_id
            WHERE se.train_id = ?
            ORDER BY se.sequence
        """.trimIndent()
        return query(sql, trainId) { cursor ->
            StopEvent(
                stationId = cursor.getInt(0),
                stationCode = cursor.getString(1),
                stationName = Station.cleanName(cursor.getString(2)),
                minutesFromMidnight = cursor.getInt(3),
                platform = cursor.getString(4),
                doorSide = cursor.getString(5)
            )
        }
    }

    fun getTimetableMetadata(): Map<String, String> =
        query("SELECT key, value FROM metadata") { it.getString(0) to it.getString(1) }.toMap()

    private fun <T> query(sql: String, vararg args: Any, row: (Cursor) -> T): List<T> =
        db()?.rawQuery(sql, args.map { it.toString() }.toTypedArray())?.use { cursor ->
            ArrayList<T>(cursor.count).apply { while (cursor.moveToNext()) add(row(cursor)) }
        }.orEmpty()

    private fun DayOfWeek.like() = "%${name.take(3)}%"

    private fun Cursor.toLeg(fromId: Int, fromName: String, toId: Int, toName: String): Leg {
        val depart = ServiceTime.normalise(getInt(getColumnIndexOrThrow("dep")))
        return Leg(
            train = toTrain(),
            fromId = fromId,
            fromName = fromName,
            toId = toId,
            toName = toName,
            depart = depart,
            arrive = ServiceTime.after(depart, getInt(getColumnIndexOrThrow("arr"))),
            platform = getString(getColumnIndexOrThrow("from_pf")),
            alightPlatform = getString(getColumnIndexOrThrow("to_pf")),
            alightDoor = getString(getColumnIndexOrThrow("to_door"))
        )
    }

    private fun Cursor.toTrain() = Train(
        id = getInt(0),
        trainNumber = getString(1),
        trainName = getString(2),
        line = getString(3),
        lineCode = getString(4),
        direction = getString(5),
        sourceStationId = getInt(6),
        destStationId = getInt(7),
        trainType = getString(8),
        isAC = getInt(9) == 1,
        is15Car = getInt(10) == 1,
        isLadiesSpecial = getInt(11) == 1,
        operatingDays = getString(12),
        departureTime = getString(13),
        arrivalTime = getString(14),
        departureMinutes = if (isNull(15)) null else getInt(15),
        arrivalMinutes = if (isNull(16)) null else getInt(16),
        stopsCount = getInt(17),
        sourceStationName = getString(18)?.let(Station::cleanName),
        destStationName = getString(19)?.let(Station::cleanName)
    )
}
