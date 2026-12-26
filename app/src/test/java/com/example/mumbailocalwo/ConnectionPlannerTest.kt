package com.example.mumbailocalwo

import com.example.mumbailocalwo.domain.Connection
import com.example.mumbailocalwo.domain.ConnectionPlanner
import com.example.mumbailocalwo.domain.Hop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionPlannerTest {
    private val dadar = 1
    private val kurla = 2

    private fun plan(feeders: List<Hop>, onward: List<Hop>) =
        ConnectionPlanner.plan(feeders, onward) { if (it == dadar) 2 else 1 }

    @Test
    fun `allows time to change trains`() {
        val onward = listOf(Hop(20, dadar, 634, 650), Hop(21, dadar, 635, 655))
        assertEquals(
            listOf(Connection(Hop(10, dadar, 600, 630), onward[1])),
            plan(listOf(Hop(10, dadar, 600, 630)), onward)
        )
    }

    @Test
    fun `a later fast train beats an earlier slow one`() {
        val result = plan(
            listOf(Hop(10, dadar, 600, 630)),
            listOf(Hop(20, dadar, 640, 700), Hop(21, dadar, 645, 670))
        )
        assertEquals(21, result.single().second.trainId)
    }

    @Test
    fun `picks the interchange that arrives first, then the better station`() {
        val feeders = listOf(Hop(10, dadar, 600, 630), Hop(10, kurla, 600, 620))
        val faster = plan(feeders, listOf(Hop(20, dadar, 640, 670), Hop(21, kurla, 630, 660)))
        assertEquals(kurla, faster.single().first.stationId)
        val tied = plan(feeders, listOf(Hop(20, dadar, 640, 670), Hop(20, kurla, 630, 670)))
        assertEquals(dadar, tied.single().first.stationId)
    }

    @Test
    fun `drops trips that leave earlier but arrive no sooner`() {
        val feeders = listOf(Hop(10, dadar, 600, 630), Hop(11, dadar, 610, 640), Hop(12, dadar, 660, 690))
        val onward = listOf(Hop(20, dadar, 650, 670), Hop(21, dadar, 700, 720))
        assertEquals(listOf(11, 12), plan(feeders, onward).map { it.first.trainId })
    }

    @Test
    fun `never changes onto the same train, and copes with no connection`() {
        assertTrue(plan(listOf(Hop(10, dadar, 600, 630)), listOf(Hop(10, dadar, 640, 700))).isEmpty())
        assertTrue(plan(listOf(Hop(10, dadar, 600, 630)), listOf(Hop(20, dadar, 500, 520))).isEmpty())
        assertTrue(plan(listOf(Hop(10, dadar, 600, 630)), emptyList()).isEmpty())
    }
}
