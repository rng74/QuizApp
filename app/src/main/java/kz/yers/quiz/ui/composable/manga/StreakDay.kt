package kz.yers.quiz.ui.composable.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.ui.theme.LocalModeTint
import kz.yers.quiz.ui.theme.QuizColors

/** Today = not played yet today. */
enum class StreakDayState { Empty, Done, Today }

@Composable
fun StreakDay(
    label: String,
    state: StreakDayState,
    modifier: Modifier = Modifier,
) {
    val tint = LocalModeTint.current
    val (background, content, borderWidth) =
        when (state) {
            StreakDayState.Empty -> Triple(Color.White, QuizColors.inkMuted, 1.5.dp)
            StreakDayState.Done -> Triple(tint, QuizColors.ink, 2.dp)
            StreakDayState.Today -> Triple(Color.White, QuizColors.ink, 3.dp)
        }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier =
            modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = label + if (state == StreakDayState.Done) ", сыграно" else ""
                }.aspectRatio(1f)
                .clip(shape)
                .background(background)
                .border(borderWidth, if (state == StreakDayState.Today) QuizColors.streakFire else QuizColors.ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (state == StreakDayState.Done) "✓" else label.uppercase(),
            color = content,
            fontWeight = FontWeight.Bold,
            fontSize = if (state == StreakDayState.Done) 18.sp else 12.sp,
        )
    }
}
