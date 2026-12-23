package kz.yers.quiz.ui.composable.share

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.AnswerMark
import kz.yers.quiz.ui.composable.manga.AnswerMarks
import kz.yers.quiz.ui.composable.manga.ImpactText
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.SpeedLines
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily

private val GlyphStyle =
    TextStyle(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle =
            LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
    )

private const val BASE_SIZE_DP = 360f

/**
 * Square share card. Internal padding/font sizes scale linearly with [size] from a 360dp design
 * baseline. Layout uses [Arrangement.SpaceBetween] so the three sections (header, score, footer)
 * always fit inside the square — no overflow, no clipping.
 */
@Composable
fun ResultShareCard(
    score: Int,
    isNewRecord: Boolean,
    modeTint: Color,
    modeDisplayName: String?,
    marks: List<AnswerMark>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val scale = size.value / BASE_SIZE_DP
    val shape = RoundedCornerShape(QuizRadii.button)
    Box(
        modifier =
            modifier
                .size(size)
                .clip(shape)
                .background(QuizColors.paper)
                .border(QuizStrokes.hero, QuizColors.ink, shape),
    ) {
        SpeedLines(
            modifier = Modifier.fillMaxSize(),
            color = modeTint,
            opacity = 0.10f,
            angleDegrees = 78f,
            spacingPx = 28f * scale,
            strokeWidthPx = 1.4f * scale,
        )
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = (18f * scale).dp, vertical = (20f * scale).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ImpactText(
                    text = "АНИМЕ КВИЗ!",
                    style = TextStyle(fontFamily = RussoOneFamily, fontSize = (32f * scale).sp),
                    tintColor = modeTint,
                )
                Spacer(Modifier.height((4f * scale).dp))
                Text(
                    text = listOfNotNull(modeDisplayName, "новый рекорд!".takeIf { isNewRecord }).joinToString(" · "),
                    fontFamily = RussoOneFamily,
                    fontSize = (15f * scale).sp,
                    color = QuizColors.ink,
                )
            }

            MangaPanel(
                modifier = Modifier.fillMaxWidth(),
                shadowOffset = QuizShadows.medium,
                contentPadding = (12f * scale).dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((5f * scale).dp),
                ) {
                    Text(
                        text = "МОЙ РЕЗУЛЬТАТ",
                        fontFamily = RussoOneFamily,
                        fontSize = (12f * scale).sp,
                        color = QuizColors.inkMuted,
                    )
                    Text(
                        text = score.toString(),
                        fontFamily = RussoOneFamily,
                        fontSize = (58f * scale).sp,
                        color = QuizColors.accentBlue,
                        style = GlyphStyle,
                    )
                    if (marks.isNotEmpty()) {
                        Text(
                            text = "Угадано ${marks.count { it == AnswerMark.CORRECT }} из ${marks.size}",
                            fontFamily = RussoOneFamily,
                            fontSize = (14f * scale).sp,
                            color = QuizColors.ink,
                        )
                        AnswerMarks(marks = marks, cell = ((if (marks.size > 20) 14f else 18f) * scale).dp)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "А ты сможешь?",
                    fontFamily = RussoOneFamily,
                    fontSize = (17f * scale).sp,
                    color = QuizColors.ink,
                )
                Text(
                    text = "«Аниме Квиз» в Google Play",
                    fontFamily = RussoOneFamily,
                    fontSize = (12f * scale).sp,
                    color = QuizColors.ink.copy(alpha = 0.75f),
                )
            }
        }
    }
}
