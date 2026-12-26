package com.example.mumbailocalwo

import com.example.mumbailocalwo.data.model.Station
import com.example.mumbailocalwo.domain.searchStations
import org.junit.Assert.assertEquals
import org.junit.Test

class StationSearchTest {
    private val stations = listOf(
        Station(1, "BELAPUR", "Belapur CBD"), Station(2, "KHARGHAR", "Kharghar"),
        Station(3, "KHAR", "Khar Road"), Station(4, "KALYAN", "Kalyan", marathiName = "कल्याण"),
        Station(5, "VKHROLI", "Vikhroli")
    )

    private fun names(query: String) = searchStations(stations, query).map { it.name }

    @Test
    fun `best matches come first`() {
        assertEquals(listOf("Khar Road", "Kharghar"), names("khar"))
        assertEquals(listOf("Kharghar", "Khar Road", "Vikhroli").sorted(), names("kh").sorted())
        assertEquals(listOf("Belapur CBD"), names("cbd"))
        assertEquals(listOf("Kalyan"), names("कल्याण"))
        assertEquals(emptyList<String>(), names("pune"))
        assertEquals(stations.size, names("  ").size)
    }

    @Test
    fun `timetable names are tidied`() {
        assertEquals("Kharghar", Station.cleanName("Kharghar - Belpada"))
        assertEquals("Vaitarana", Station.cleanName("VAITARANA"))
        assertEquals("CSMT", Station.cleanName("CSMT"))
        assertEquals("Belapur CBD", Station.cleanName("Belapur CBD"))
    }
}
