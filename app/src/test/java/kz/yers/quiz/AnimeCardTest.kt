package kz.yers.quiz

import kz.yers.quiz.data.notifications.pickReminder
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.Rarity
import kz.yers.quiz.model.nearestFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeCardTest {
    private fun card(
        title: String,
        count: Int,
        updatedAt: Long = 0,
    ) = AnimeCard(title, title, "", Rarity.COMMON, count, updatedAt)

    private fun reminder(
        today: Long,
        lastActiveDay: Long = today - 1,
        streakAtRisk: Boolean = false,
        cards: List<AnimeCard> = emptyList(),
    ) = pickReminder(today, lastActiveDay, 4, streakAtRisk, cards)

    @Test
    fun aCardOpensAtTheGoal() {
        assertFalse(card("a", AnimeCard.GOAL - 1).isOpen)
        assertTrue(card("a", AnimeCard.GOAL).isOpen)
        assertEquals(0, card("a", AnimeCard.GOAL + 4).left)
    }

    @Test
    fun theNearestCardComesFirstAndOpenOnesAreLeftOut() {
        val cards = listOf(card("one", 1, 1), card("open", 3, 0), card("late", 2, 9), card("early", 2, 5))
        assertEquals(listOf("early", "late", "one"), cards.nearestFirst().map { it.title })
    }

    @Test
    fun rarityFollowsTheRank() {
        assertEquals(Rarity.COMMON, Rarity.ofRank(0))
        assertEquals(Rarity.RARE, Rarity.ofRank(150))
        assertEquals(Rarity.EPIC, Rarity.ofRank(500))
        assertEquals(Rarity.LEGENDARY, Rarity.ofRank(1200))
    }

    @Test
    fun aStreakAtRiskGoesBeforeCards() {
        for (day in 20_000L..20_005L) {
            assertEquals("streak", reminder(day, streakAtRisk = true, cards = listOf(card("a", 2)))?.kind)
        }
    }

    @Test
    fun cardsAndTheDailyTakeTurns() {
        val kinds = (20_001L..20_006L).map { reminder(it, cards = listOf(card("a", 2)))?.kind }
        assertEquals(4, kinds.count { it == "card" })
        assertEquals(2, kinds.count { it == "daily" })
        assertTrue((20_001L..20_006L).all { reminder(it)?.kind == "daily" })
    }

    @Test
    fun textsChangeFromDayToDay() {
        assertEquals(3, (20_001L..20_009L).map { reminder(it)?.body }.toSet().size)
        assertEquals(3, (0L..8L).map { reminder(20_001L + 3 * it)?.body }.toSet().size)
        val cards = listOf(card("a", 2), card("b", 2), card("c", 1))
        val named = (20_001L..20_012L).mapNotNull { reminder(it, cards = cards) }.filter { it.kind == "card" }.map { it.body }
        assertTrue(named.any { "«a»" in it } && named.any { "«b»" in it })
        assertTrue("a card further away waits", named.none { "«c»" in it })
    }

    @Test
    fun theLongerAwayTheRarer() {
        fun sent(days: IntRange) = days.count { reminder(20_000L + it, lastActiveDay = 20_000L) != null }
        assertEquals(7, sent(1..7))
        assertTrue(sent(8..30) in 7..8)
        assertTrue(sent(31..90) in 8..9)
        assertNull(reminder(20_200L, lastActiveDay = 20_000L))
    }
}
