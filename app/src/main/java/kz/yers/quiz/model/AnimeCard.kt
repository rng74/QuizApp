package kz.yers.quiz.model

import androidx.compose.ui.graphics.Color
import kz.yers.quiz.ui.theme.QuizColors

/** How well known an anime is, by its rank in the catalog. Shown on its card. */
enum class Rarity(
    val label: String,
    val plural: String,
    val tint: Color,
    /** The first rank that is too low for this rarity. */
    val endRank: Int,
) {
    COMMON("Обычная", "Обычные", QuizColors.modeEasy, 150),
    RARE("Редкая", "Редкие", QuizColors.accentBlue, 500),
    EPIC("Эпическая", "Эпические", QuizColors.hintPurple, 1200),
    LEGENDARY("Легендарная", "Легендарные", QuizColors.goldDeep, Int.MAX_VALUE),
    ;

    companion object {
        fun ofRank(rank: Int): Rarity = entries.first { rank < it.endRank }
    }
}

/** An anime the player has recognised at least once. Its poster opens after [GOAL] right answers. */
data class AnimeCard(
    val title: String,
    val titleOrig: String,
    val posterLink: String,
    val rarity: Rarity,
    val correctCount: Int,
    val updatedAt: Long = 0L,
) {
    val isOpen: Boolean get() = correctCount >= GOAL
    val left: Int get() = (GOAL - correctCount).coerceAtLeast(0)

    companion object {
        /**
         * Players answer about six questions a game, so with five right answers the first card
         * took more games than most people ever play.
         */
        const val GOAL = 3
    }
}

/** Cards still to open, the nearest first; among equals the one that has waited longest. */
fun List<AnimeCard>.nearestFirst(): List<AnimeCard> =
    filter { !it.isOpen }.sortedWith(compareBy<AnimeCard> { it.left }.thenBy { it.updatedAt })
