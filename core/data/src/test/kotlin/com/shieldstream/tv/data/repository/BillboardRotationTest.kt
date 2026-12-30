package com.shieldstream.tv.data.repository

import com.shieldstream.tv.model.FeaturedBadge
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillboardRotationTest {

    private fun pick(id: Int, type: MediaType = MediaType.MOVIE, badge: FeaturedBadge = FeaturedBadge.POPULAR) = BillboardPick(type, id, badge)

    private val pool = (1..8).map { pick(it, badge = FeaturedBadge.NEW) } +
        (9..26).map { pick(it, if (it % 2 == 0) MediaType.TV else MediaType.MOVIE) } +
        (27..30).map { pick(it, badge = FeaturedBadge.ACCLAIMED) }

    @Test
    fun `thirty titles last six days without repeating`() {
        val shown = HashMap<String, String>()
        val days = (1..7).map { day ->
            chooseBillboards(pool, HomeFilter.ALL, shown).also { picks -> picks.forEach { shown[it.key] = "2026-12-0$day" } }
        }

        assertEquals(30, days.take(6).flatten().distinct().size)
        // Agotada la reserva, vuelve lo del primer día.
        assertEquals(days[0].toSet(), days[6].toSet())
    }

    @Test
    fun `each day mixes new, popular, a series and an acclaimed one`() {
        val picks = chooseBillboards(pool, HomeFilter.ALL, emptyMap())

        assertEquals(listOf(1, 9, 10, 2, 27), picks.map { it.id })
    }

    @Test
    fun `what is on Home is not on the other screens`() {
        val picks = chooseBillboards(pool, HomeFilter.MOVIES, emptyMap(), blocked = setOf("MOVIE:1", "MOVIE:27"))

        assertTrue(picks.none { it.id == 1 || it.id == 27 })
        assertEquals(5, picks.size)
    }

    @Test
    fun `a started title leaves its place to another and the rest stay`() {
        val today = listOf(pick(1), pick(2), pick(3))
        val small = today + pick(4) + pick(5) + pick(6)

        val picks = replaceBlocked(today, small, lastShown = mapOf("MOVIE:4" to "2026-12-01"), blocked = setOf("MOVIE:2", "MOVIE:5"))

        assertEquals(listOf(1, 6, 3), picks.map { it.id })
        assertEquals(listOf(1), replaceBlocked(listOf(pick(1), pick(2)), listOf(pick(1), pick(2)), emptyMap(), setOf("MOVIE:2")).map { it.id })
    }

    @Test
    fun `picks survive being saved`() {
        assertEquals("2026-12-30" to pool, decodePicks(encodePicks("2026-12-30", pool)))
        assertEquals(null, decodePicks(null))
        assertEquals(null, decodePicks("2026-12-30|"))
    }
}
