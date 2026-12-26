package com.example.mumbailocalwo.domain

import com.example.mumbailocalwo.data.model.Station

/** Finds stations by typed or spoken text. Best matches come first; Marathi names work too. */
fun searchStations(stations: List<Station>, query: String): List<Station> {
    val q = query.trim()
    if (q.isEmpty()) return stations
    fun score(s: Station): Int? = when {
        s.name.equals(q, ignoreCase = true) || s.code.equals(q, ignoreCase = true) -> 0
        s.name.startsWith(q, ignoreCase = true) -> 1
        s.name.split(" ").any { it.startsWith(q, ignoreCase = true) } -> 2
        s.name.contains(q, ignoreCase = true) || s.code.contains(q, ignoreCase = true) -> 3
        s.marathiName?.contains(q) == true -> 3
        else -> null
    }
    return stations.mapNotNull { s -> score(s)?.let { s to it } }
        .sortedWith(compareBy({ it.second }, { it.first.name }))
        .map { it.first }
}
