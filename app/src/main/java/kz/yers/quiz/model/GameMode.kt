package kz.yers.quiz.model

import androidx.compose.ui.graphics.Color
import kz.yers.quiz.ui.theme.QuizColors

enum class GameMode(
    val shortLabel: String,
    val rule: String,
    val tint: Color,
) {
    EASY("Изи", "Самые популярные аниме", QuizColors.modeEasy),
    NORMAL("Норм", "Известные аниме", QuizColors.modeNormal),
    RANDOM("Рандом", "Любой трек из базы", QuizColors.modeRandom),
    SHIT("Шарю", "Редкие аниме для знатоков", QuizColors.modeShit),
}
