package kz.yers.quiz

import kz.yers.quiz.model.MAX_PLAYER_NAME_LENGTH
import kz.yers.quiz.model.cleanPlayerName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerNameTest {
    @Test
    fun trimsAndCollapsesSpaces() {
        assertEquals("Аска Лэнгли", cleanPlayerName("  Аска   Лэнгли "))
    }

    @Test
    fun rejectsInvisibleNames() {
        listOf("", "   ", "\u200B\u200B", "\n\t").forEach { assertNull(cleanPlayerName(it)) }
    }

    @Test
    fun neverExceedsTheServerLimitOrSplitsAnEmoji() {
        assertEquals(MAX_PLAYER_NAME_LENGTH, cleanPlayerName("я".repeat(60))!!.length)
        val name = cleanPlayerName("я".repeat(MAX_PLAYER_NAME_LENGTH - 1) + "🔥")!!
        assertEquals("я".repeat(MAX_PLAYER_NAME_LENGTH - 1), name)
    }
}
