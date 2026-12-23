package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kz.yers.quiz.QuizAppViewModel
import kz.yers.quiz.model.DailyLiveStats
import kz.yers.quiz.model.DailyState
import kz.yers.quiz.model.isStreakDay
import kz.yers.quiz.repo.DAILY_TRACKS
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaChip
import kz.yers.quiz.ui.composable.manga.MangaChipVariant
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.StreakDay
import kz.yers.quiz.ui.composable.manga.StreakDayState
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.daysText
import kz.yers.quiz.utils.plural
import kz.yers.quiz.utils.timeToNextDaily

@Composable
fun DailyChallengeScreen(
    state: DailyState,
    onPlay: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(0.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    DailyHero(state = state, onPlay = onPlay)
                    StreakStrip(state.streakDays, state.lastPlayedDay)
                    state.liveStats?.let { StatsRow(it) }
                    state.previousTrackTitle?.let {
                        Text(text = "Вчера звучали: $it", fontSize = 13.sp, color = QuizColors.inkMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun DailyHero(
    state: DailyState,
    onPlay: () -> Unit,
) {
    val played = state.attempt != null
    val timeLeft by produceState(timeToNextDaily()) {
        while (true) {
            delay(10_000L)
            value = timeToNextDaily()
        }
    }
    MangaPanel(modifier = Modifier.fillMaxWidth(), background = QuizColors.tintGlow, contentPadding = 18.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(text = state.today, fontSize = 13.sp, color = QuizColors.ink.copy(alpha = 0.8f))
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (played) "НА СЕГОДНЯ ВСЁ" else "$DAILY_TRACKS ТРЕКОВ ДНЯ",
                fontFamily = RussoOneFamily,
                fontSize = 28.sp,
                color = QuizColors.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text =
                    if (played) {
                        "Сегодня уже сыграно. Возвращайся завтра!"
                    } else {
                        "Они одинаковые для всех игроков, а очки двойные. Попытка одна."
                    },
                fontSize = 15.sp,
                color = QuizColors.ink,
            )
            Spacer(Modifier.height(14.dp))
            if (played) {
                val a = state.attempt!!
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MangaChip(label = "Угадано ${a.correctCount} из ${a.totalTracks}")
                    MangaChip(
                        label = "${a.score} ${plural(a.score, "очко", "очка", "очков")}",
                        variant = MangaChipVariant.Ink,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Следующий вызов через $timeLeft",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = QuizColors.ink,
                )
            } else {
                MangaButton(label = "Играть", onClick = onPlay, modifier = Modifier.fillMaxWidth(), minHeight = 56.dp)
                Spacer(Modifier.height(8.dp))
                Text(text = "До конца дня: $timeLeft", fontSize = 13.sp, color = QuizColors.ink.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun StreakStrip(
    streakDays: Int,
    lastPlayedDay: Long,
) {
    val labels = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    val date = java.time.LocalDate.now()
    val today = date.dayOfWeek.value - 1 // monday=0
    val monday = date.toEpochDay() - today
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (streakDays > 0) "Серия: ${daysText(streakDays)}" else "Серия",
            fontFamily = RussoOneFamily,
            fontSize = 16.sp,
            color = QuizColors.ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            labels.forEachIndexed { i, label ->
                val state =
                    when {
                        i == today && lastPlayedDay < date.toEpochDay() -> StreakDayState.Today
                        i <= today && isStreakDay(monday + i, streakDays, lastPlayedDay) -> StreakDayState.Done
                        else -> StreakDayState.Empty
                    }
                StreakDay(
                    label = label,
                    state = state,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val left = STREAK_BONUS_DAYS - streakDays % STREAK_BONUS_DAYS
        Text(
            text = "Ещё ${daysText(left)} подряд, и получишь 50 монет",
            fontSize = 14.sp,
            color = QuizColors.inkMuted,
        )
    }
}

private const val STREAK_BONUS_DAYS = 7

@Composable
private fun StatsRow(stats: DailyLiveStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        stats.myRank?.let { StatPanel(label = "твоё место", value = "#$it", modifier = Modifier.weight(1f)) }
        StatPanel(label = "сыграли", value = stats.players.toString(), modifier = Modifier.weight(1f))
        StatPanel(
            label = "угадали ${QuizAppViewModel.DAILY_SOLVED_MIN}+",
            value = "${stats.solvedPct}%",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatPanel(
    label: String,
    value: String,
    modifier: Modifier,
) {
    MangaPanel(modifier = modifier, shadowOffset = QuizShadows.small, contentPadding = 10.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value,
                fontFamily = RussoOneFamily,
                fontSize = 22.sp,
                color = QuizColors.ink,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = QuizColors.inkMuted,
            )
        }
    }
}
