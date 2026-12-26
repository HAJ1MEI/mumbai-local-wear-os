package com.example.mumbailocalwo

import com.example.mumbailocalwo.data.model.StopEvent
import com.example.mumbailocalwo.live.LivePosition
import com.example.mumbailocalwo.live.LiveStatusParser
import com.example.mumbailocalwo.live.locateTrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LivePositionTest {
    private val stops = listOf("Kalyan", "Dombivli", "Diva Jn", "Thane", "Dadar")
        .mapIndexed { i, name -> StopEvent(i, name.uppercase(), name, i, null, null) }

    private fun locate(message: String) = locateTrain(stops, LiveStatusParser.parse(message))

    @Test
    fun `finds the train at or between stops`() {
        assertEquals(LivePosition(3, false), locate("At THANE, 5 min Late"))
        assertEquals(LivePosition(2, false), locate("At DIVA JUNCTION, On Time"))
        assertEquals(LivePosition(2, true), locate("Between DIVA-THANE, 3 min Late"))
        assertEquals(LivePosition(3, true), locate("Crossed THANE, On Time"))
    }

    @Test
    fun `handles a stretch where the train skips one station`() {
        assertEquals(LivePosition(3, true), locate("Between THANE-MULUND, 3 min Late"))
        assertEquals(LivePosition(3, true), locate("Between MATUNGA-DADAR, 3 min Late"))
    }

    @Test
    fun `gives up on unknown places and cancelled trains`() {
        assertNull(locate("At PUNE, On Time"))
        assertNull(locate("Cancellation Reported"))
        assertNull(locateTrain(stops, null))
    }

    @Test
    fun `summaries are readable`() {
        assertEquals("5 min late · at Thane", LiveStatusParser.parse("At THANE, 5 min Late").summary)
        assertEquals("On time · Diva – Thane", LiveStatusParser.parse("Between DIVA-THANE, On Time").summary)
        assertEquals("4 min late · at Prabhadevi", LiveStatusParser.parse("Reaching DADAR(at PRABHADEVI now), 4 min Late").summary)
        assertEquals("Short terminate at Thane", LiveStatusParser.parse("Short terminate at Thane").summary)
        assertEquals("At Thane", LiveStatusParser.parse("At THANE").summary)
    }
}
