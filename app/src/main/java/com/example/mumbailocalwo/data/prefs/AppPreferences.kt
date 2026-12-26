package com.example.mumbailocalwo.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * User preferences, kept outside the timetable database so updates never erase them.
 * Stations are stored by code: their row ids can change when the timetable is regenerated.
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("mumbai_local_prefs", Context.MODE_PRIVATE)

    private companion object {
        const val KEY_ROUTE = "route"
        const val KEY_SAVED_ROUTES = "saved_routes"
        const val KEY_RECENT_CODES = "recent_station_codes"
        const val KEY_AUTO_LIVE = "auto_live_enabled"
        const val KEY_LAST_UPDATE_CHECK = "last_update_check"

        // Version 1.0 stored row ids. Read once to carry the last search over.
        const val KEY_OLD_FROM = "last_from_id"
        const val KEY_OLD_TO = "last_to_id"

        const val MAX_RECENTS = 5
        const val MAX_SAVED = 8
    }

    var autoLiveEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_LIVE, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_LIVE, value) }

    var lastUpdateCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_UPDATE_CHECK, value) }

    /** Last route viewed, as from/to station codes. Drives Home, the tile and the complication. */
    var routeCodes: Pair<String, String>?
        get() = prefs.getString(KEY_ROUTE, null)?.toRoute()
        set(value) = prefs.edit {
            if (value == null) remove(KEY_ROUTE) else putString(KEY_ROUTE, value.encode())
        }

    var savedRouteCodes: List<Pair<String, String>>
        get() = prefs.getString(KEY_SAVED_ROUTES, null).orEmpty().split(",").mapNotNull { it.toRoute() }
        set(value) = prefs.edit {
            putString(KEY_SAVED_ROUTES, value.take(MAX_SAVED).joinToString(",") { it.encode() })
        }

    val recentStationCodes: List<String>
        get() = prefs.getString(KEY_RECENT_CODES, null).orEmpty().split(",").filter { it.isNotBlank() }

    fun addRecentStation(code: String) = prefs.edit {
        putString(KEY_RECENT_CODES, (listOf(code) + (recentStationCodes - code)).take(MAX_RECENTS).joinToString(","))
    }

    /** Returns the row ids of the last search made in version 1.0, then forgets them. */
    fun takeOldRouteIds(): Pair<Int, Int>? {
        if (!prefs.contains(KEY_OLD_FROM) && !prefs.contains(KEY_OLD_TO)) return null
        val from = prefs.getLong(KEY_OLD_FROM, -1L).toInt()
        val to = prefs.getLong(KEY_OLD_TO, -1L).toInt()
        prefs.edit { remove(KEY_OLD_FROM); remove(KEY_OLD_TO) }
        return if (from > 0 && to > 0) from to to else null
    }

    fun clearHistory() = prefs.edit {
        remove(KEY_ROUTE)
        remove(KEY_SAVED_ROUTES)
        remove(KEY_RECENT_CODES)
        remove(KEY_OLD_FROM)
        remove(KEY_OLD_TO)
    }

    private fun Pair<String, String>.encode() = "$first>$second"

    private fun String.toRoute(): Pair<String, String>? {
        val parts = split(">")
        return if (parts.size == 2) parts[0] to parts[1] else null
    }
}
