package kz.yers.quiz

import kz.yers.quiz.ui.composable.screen.duelCodeFrom
import kz.yers.quiz.ui.composable.screen.friendCodeFrom
import kz.yers.quiz.utils.daysText
import kz.yers.quiz.utils.duelInviteText
import kz.yers.quiz.utils.friendInviteText
import kz.yers.quiz.utils.timeToNextDaily
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class TextsTest {
    @Test
    fun russianPlurals() {
        assertEquals(
            listOf("0 дней", "1 день", "2 дня", "5 дней", "11 дней", "21 день", "112 дней"),
            listOf(0, 1, 2, 5, 11, 21, 112).map(::daysText),
        )
    }

    @Test
    fun timeLeftUntilMidnight() {
        assertEquals("16 ч 58 мин", timeToNextDaily(LocalDateTime.of(2026, 12, 31, 7, 2)))
        assertEquals("15 мин", timeToNextDaily(LocalDateTime.of(2026, 12, 31, 23, 45)))
        assertEquals("1 мин", timeToNextDaily(LocalDateTime.of(2026, 12, 31, 23, 59, 30)))
    }

    @Test
    fun duelCodeAcceptsRussianLookalikes() {
        assertEquals("ABK234", duelCodeFrom(" авк-234 56"))
        assertEquals("", duelCodeFrom("ЖЩ"))
    }

    @Test
    fun duelCodeIsFoundInsideTheInvitation() {
        assertEquals("ABK234", duelCodeFrom(duelInviteText("ABK234")))
        assertEquals("ABK234", duelCodeFrom(duelInviteText("ABK234").replace('\n', ' ')))
    }

    @Test
    fun friendCodeIsFoundInsideTheInvitation() {
        val code = "cYlKLXVW5wbNA0UFxYKj1swLTN52"
        assertEquals(code, friendCodeFrom(friendInviteText(code)))
        assertEquals(code, friendCodeFrom("  $code\n"))
        assertEquals("httpsab", friendCodeFrom("https://a/b"))
    }
}
