package com.example.mumbailocalwo.data.model

import java.util.Locale

/** A railway station and the lines that call there. */
data class Station(
    val id: Int,
    val code: String,
    val name: String,
    val marathiName: String? = null,
    val liveCode: String? = null,
    val lineCodes: List<String> = emptyList()
) {
    companion object {
        /**
         * Tidies names from the timetable for a small screen: drops sponsor suffixes
         * ("Kharghar - Belpada") and undoes all-caps ("VAITARANA"), keeping short codes like CSMT.
         */
        fun cleanName(raw: String): String {
            val name = raw.substringBefore(" - ").trim()
            if (name.length <= 4 || name.any { it.isLowerCase() }) return name
            return name.lowercase(Locale.ROOT).split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
    }
}

/** A line and direction that can be boarded at a station. */
data class StationDirectionOption(
    val lineCode: String,
    val lineName: String,
    val directionFlag: String,
    val shortLabel: String
)

/** An origin and destination the user travels between. */
data class Route(val from: Station, val to: Station) {
    fun reversed() = Route(to, from)
}
