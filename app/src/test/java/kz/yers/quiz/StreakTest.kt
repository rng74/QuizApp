package kz.yers.quiz

import kz.yers.quiz.model.isStreakDay
import kz.yers.quiz.model.liveStreak
import kz.yers.quiz.model.nextStreak
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    @Test
    fun growsOncePerDayAndRestartsAfterAGap() {
        assertEquals(4, nextStreak(current = 4, lastPlayedDay = 100, today = 100))
        assertEquals(5, nextStreak(current = 4, lastPlayedDay = 99, today = 100))
        assertEquals(1, nextStreak(current = 4, lastPlayedDay = 98, today = 100))
        assertEquals(4, nextStreak(current = 4, lastPlayedDay = 101, today = 100)) // flew west
        assertEquals(1, nextStreak(current = 0, lastPlayedDay = 0, today = 100))
    }

    @Test
    fun brokenStreakIsShownAsZero() {
        assertEquals(4, liveStreak(stored = 4, lastPlayedDay = 100, today = 100))
        assertEquals(4, liveStreak(stored = 4, lastPlayedDay = 99, today = 100))
        assertEquals(0, liveStreak(stored = 4, lastPlayedDay = 98, today = 100))
    }

    @Test
    fun marksExactlyTheDaysOfTheStreak() {
        val marked = (95L..102L).filter { isStreakDay(it, streakDays = 3, lastPlayedDay = 100) }
        assertEquals(listOf(98L, 99L, 100L), marked)
        assertEquals(false, isStreakDay(100, streakDays = 0, lastPlayedDay = 100))
    }
}
