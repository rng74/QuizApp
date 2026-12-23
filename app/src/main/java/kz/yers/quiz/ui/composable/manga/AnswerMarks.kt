package kz.yers.quiz.ui.composable.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.yers.quiz.model.AnswerMark
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.errorColor
import kz.yers.quiz.ui.theme.successColor

private const val PER_ROW = 10

/** One square per question, in play order: right, wrong or skipped. */
@Composable
fun AnswerMarks(
    marks: List<AnswerMark>,
    cell: Dp,
    modifier: Modifier = Modifier,
) {
    val gap = cell / 5
    Column(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                contentDescription = "Угадано ${marks.count { it == AnswerMark.CORRECT }} из ${marks.size}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        marks.chunked(PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { mark ->
                    val color =
                        when (mark) {
                            AnswerMark.CORRECT -> successColor()
                            AnswerMark.WRONG -> errorColor()
                            AnswerMark.SKIPPED -> QuizColors.switchOffTrack
                        }
                    Box(
                        modifier =
                            Modifier
                                .size(cell)
                                .clip(RoundedCornerShape(cell / 5))
                                .background(color)
                                .border(1.5.dp, QuizColors.ink, RoundedCornerShape(cell / 5)),
                    )
                }
            }
        }
    }
}
