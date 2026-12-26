package com.example.mumbailocalwo

import com.example.mumbailocalwo.data.model.Train
import com.example.mumbailocalwo.domain.Journey
import com.example.mumbailocalwo.domain.Leg
import com.example.mumbailocalwo.domain.ServiceNow
import com.example.mumbailocalwo.domain.ServiceTime
import com.example.mumbailocalwo.domain.splitAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZonedDateTime

class ServiceTimeTest {
    private fun at(hour: Int, minute: Int) = // 3 October 2026 is a Saturday
        ServiceNow.of(ZonedDateTime.of(2026, 10, 3, hour, minute, 0, 0, ServiceTime.ZONE))

    private fun journey(clockMinutes: Int): Journey {
        val train = Train(
            clockMinutes, "$clockMinutes", null, "CENTRAL", "C", "UP", 1, 2, "SLOW",
            operatingDays = "SAT", departureTime = null, arrivalTime = null, departureMinutes = null, arrivalMinutes = null
        )
        val depart = ServiceTime.normalise(clockMinutes)
        return Journey(listOf(Leg(train, 1, "A", 2, "B", depart, depart + 30, null)))
    }

    @Test
    fun `after midnight still belongs to the evening before`() {
        assertEquals(ServiceNow(DayOfWeek.SATURDAY, 23 * 60 + 50), at(23, 50))
        assertEquals(ServiceNow(DayOfWeek.FRIDAY, 1440 + 10), at(0, 10))
        assertEquals(ServiceNow(DayOfWeek.FRIDAY, 1440 + 179), at(2, 59))
        assertEquals(ServiceNow(DayOfWeek.SATURDAY, 180), at(3, 0))
    }

    @Test
    fun `last trains after midnight are upcoming late in the evening`() {
        val trains = listOf(journey(8 * 60), journey(23 * 60 + 55), journey(20)).sortedBy { it.depart }
        assertEquals(listOf(1435, 1460), splitAt(trains, at(23, 50).minute).upcoming.map { it.depart })
        // At 00:10 the morning train has gone; only the 00:20 is left.
        assertEquals(listOf(1460), splitAt(trains, at(0, 10).minute).upcoming.map { it.depart })
    }

    @Test
    fun `a late train stays catchable until its expected departure`() {
        val trains = listOf(journey(600), journey(610))
        assertEquals(1, splitAt(trains, 604).upcoming.size)
        assertEquals(2, splitAt(trains, 604) { if (it.id == 600) 5 else 0 }.upcoming.size)
        val delayed = splitAt(trains, 600) { if (it.id == 600) 25 else 0 }.upcoming
        assertEquals("the train that really leaves first is listed first", listOf(610, 600), delayed.map { it.depart })
        assertEquals("early trains keep their timetable time", 2, splitAt(trains, 600) { -5 }.upcoming.size)
    }

    @Test
    fun `warns when a late train breaks the change`() {
        val first = journey(600).first // arrives 630
        val trip = Journey(listOf(first, first.copy(depart = 640, arrive = 670)))
        assertEquals(false, trip.missesChange(0))
        assertEquals(false, trip.missesChange(5))
        assertEquals(true, trip.missesChange(6))
        assertEquals("direct trips have no change to miss", false, journey(600).missesChange(30))
    }

    @Test
    fun `a train reported past the station is gone`() {
        val trains = listOf(journey(600), journey(610))
        assertEquals(listOf(610), splitAt(trains, 595, hasLeft = { it.depart == 600 }).upcoming.map { it.depart })
    }

    @Test
    fun `arrival rolls past midnight`() {
        assertEquals(1445, ServiceTime.after(1430, 5))
        assertEquals(630, ServiceTime.after(600, 630))
        assertEquals("00:05", ServiceTime.clock(1445))
    }

    @Test
    fun `times follow a 12-hour watch`() {
        try {
            ServiceTime.use24Hour = false
            assertEquals(listOf("6:05", "12:00", "12:20", "9:07"), listOf(1085, 720, 1460, 547).map(ServiceTime::clock))
            assertEquals(listOf("pm", "pm", "am", "am"), listOf(1085, 720, 1460, 547).map(ServiceTime::amPm))
        } finally {
            ServiceTime.use24Hour = true
        }
        assertEquals("18:05", ServiceTime.clock(1085))
    }

    @Test
    fun `durations read naturally`() {
        assertEquals("45 min", ServiceTime.duration(45))
        assertEquals("1 h", ServiceTime.duration(60))
        assertEquals("1 h 5 min", ServiceTime.duration(65))
    }
}
