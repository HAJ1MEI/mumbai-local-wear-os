package com.example.mumbailocalwo.data.db

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.data.model.StationDirectionOption

/** Station queries. */
class StationDao(private val db: () -> SQLiteDatabase?) {

    fun getAllStations(): List<Station> {
        val sql = """
            SELECT s.id, s.code, s.name, s.marathi_name, s.live_code, GROUP_CONCAT(sl.line_code, ',')
            FROM stations s
            LEFT JOIN station_lines sl ON s.id = sl.station_id
            GROUP BY s.id
        """.trimIndent()
        return db()?.rawQuery(sql, null)?.use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toStation()) }
        }.orEmpty().sortedBy { it.name }
    }

    /** Lines and directions that trains leave this station in. */
    fun getStationDirections(stationId: Int): List<StationDirectionOption> {
        val sql = """
            SELECT DISTINCT t.line_code, l.name, t.direction, ld.short_label
            FROM stop_events se
            JOIN trains t ON se.train_id = t.id
            JOIN lines l ON t.line_code = l.line_code
            JOIN line_directions ld ON t.line_code = ld.line_code AND t.direction = ld.direction_flag
            WHERE se.station_id = ? AND se.sequence < t.stops_count - 1
            ORDER BY t.line_code, t.direction
        """.trimIndent()
        return db()?.rawQuery(sql, arrayOf(stationId.toString()))?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        StationDirectionOption(
                            lineCode = cursor.getString(0),
                            lineName = cursor.getString(1),
                            directionFlag = cursor.getString(2),
                            shortLabel = cursor.getString(3)
                        )
                    )
                }
            }
        }.orEmpty()
    }

    private fun Cursor.toStation() = Station(
        id = getInt(0),
        code = getString(1),
        name = Station.cleanName(getString(2)),
        marathiName = getString(3),
        liveCode = getString(4),
        lineCodes = getString(5)?.split(",")?.distinct()?.sorted().orEmpty()
    )
}
