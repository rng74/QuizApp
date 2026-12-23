package kz.yers.quiz.model

import androidx.compose.ui.graphics.Color
import kz.yers.quiz.ui.theme.QuizColors

enum class GameMode(
    val displayName: String,
    val shortLabel: String,
    val rule: String,
    val tint: Color,
) {
    EASY("Изи 8.3+", "Изи", "Самые популярные аниме", QuizColors.modeEasy),
    NORMAL("Норм 7.5+", "Норм", "Известные аниме", QuizColors.modeNormal),
    RANDOM("Рандом ~", "Рандом", "Любой трек из базы", QuizColors.modeRandom),
    SHIT("Шарю ≤6", "Шарю", "Редкие аниме для знатоков", QuizColors.modeShit),
}
