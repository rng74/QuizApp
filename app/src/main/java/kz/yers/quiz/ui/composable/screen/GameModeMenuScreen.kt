package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kz.yers.quiz.R
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.DailyAttemptSummary
import kz.yers.quiz.model.DailyLiveStats
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.nearestFirst
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.icon
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.daysText
import kz.yers.quiz.utils.plural
import kz.yers.quiz.utils.timeToNextDaily

/**
 * Home: one obvious thing to do (play), today's daily, then everything else. A returning player
 * who hasn't done today's daily sees it first — it's the only thing here that expires.
 */
@Composable
fun GameModeMenuScreen(
    streakDays: Int,
    bestScoreByMode: Map<GameMode, Int>,
    recordModeJustSet: GameMode?,
    lastMode: GameMode?,
    dailyStats: DailyLiveStats? = null,
    dailyAttempt: DailyAttemptSummary? = null,
    playedToday: Boolean = false,
    onGameModeSelected: (GameMode) -> Unit,
    onPlayDaily: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenDuel: () -> Unit = {},
    cards: List<AnimeCard> = emptyList(),
    onOpenCards: () -> Unit = {},
) {
    val mainMode = lastMode ?: GameMode.EASY
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val daily = @Composable { DailyCard(dailyStats, dailyAttempt, onPlay = onPlayDaily, onOpen = onOpenDaily) }
        val dailyFirst = lastMode != null && dailyAttempt == null
        if (dailyFirst) daily()
        PlayPanel(
            mode = mainMode,
            best = bestScoreByMode[mainMode] ?: 0,
            isNewPlayer = lastMode == null,
            isNewRecord = recordModeJustSet == mainMode,
            onPlay = { onGameModeSelected(mainMode) },
        )
        if (!dailyFirst) daily()
        if (cards.isNotEmpty()) CardsRow(cards, onClick = onOpenCards)
        StreakRow(streakDays = streakDays, playedToday = playedToday, onClick = onOpenDaily)
        Text(
            text = "ДРУГИЕ РЕЖИМЫ",
            fontFamily = RussoOneFamily,
            fontSize = 14.sp,
            letterSpacing = 1.sp,
            color = QuizColors.ink,
        )
        // The three other modes and the duel, two per row; null stands for the duel.
        val others: List<GameMode?> = GameMode.entries.filter { it != mainMode } + null
        others.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { mode ->
                    val card = Modifier.weight(1f).fillMaxHeight()
                    if (mode == null) {
                        DuelCard(modifier = card, onClick = onOpenDuel)
                    } else {
                        ModeCard(
                            mode = mode,
                            best = bestScoreByMode[mode] ?: 0,
                            modifier = card,
                            onClick = { onGameModeSelected(mode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayPanel(
    mode: GameMode,
    best: Int,
    isNewPlayer: Boolean,
    isNewRecord: Boolean,
    onPlay: () -> Unit,
) {
    MangaPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp, onClick = onPlay) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ModeIcon(mode, size = 80)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNewPlayer) "Начни отсюда" else "Продолжить",
                        fontSize = 13.sp,
                        color = QuizColors.inkMuted,
                    )
                    Text(
                        text = mode.shortLabel.uppercase(),
                        fontFamily = RussoOneFamily,
                        fontSize = 26.sp,
                        color = QuizColors.ink,
                    )
                    Text(text = mode.rule, fontSize = 13.sp, color = QuizColors.inkMuted)
                    if (best > 0) {
                        Text(
                            text = if (isNewRecord) "Новый рекорд: $best" else "Рекорд: $best",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = QuizColors.ink,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            MangaButton(label = "Играть", onClick = onPlay, modifier = Modifier.fillMaxWidth(), minHeight = 56.dp)
        }
    }
}

@Composable
private fun DailyCard(
    stats: DailyLiveStats?,
    attempt: DailyAttemptSummary?,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
) {
    val timeLeft by produceState(timeToNextDaily()) {
        while (true) {
            delay(10_000L)
            value = timeToNextDaily()
        }
    }
    MangaPanel(
        modifier = Modifier.fillMaxWidth(),
        background = QuizColors.tintGlow,
        shadowOffset = QuizShadows.medium,
        contentPadding = 12.dp,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = MangaIcons.Daily,
                contentDescription = null,
                tint = QuizColors.ink,
                modifier = Modifier.size(32.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Дневной вызов",
                    fontFamily = RussoOneFamily,
                    fontSize = 16.sp,
                    color = QuizColors.ink,
                )
                Text(
                    text =
                        if (attempt == null) {
                            "Осталось $timeLeft"
                        } else {
                            val place = stats?.myRank?.let { " · ты #$it" }.orEmpty()
                            "Угадано ${attempt.correctCount} из ${attempt.totalTracks}$place"
                        },
                    fontSize = 13.sp,
                    color = QuizColors.ink.copy(alpha = 0.8f),
                )
                if (attempt != null) {
                    Text(text = "Следующий через $timeLeft", fontSize = 12.sp, color = QuizColors.ink.copy(alpha = 0.8f))
                }
            }
            if (attempt == null) {
                MangaButton(
                    label = "Играть",
                    variant = MangaButtonVariant.Ink,
                    onClick = onPlay,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                )
            } else {
                Text(text = "✓", fontWeight = FontWeight.Bold, fontSize = 26.sp, color = QuizColors.ink)
            }
        }
    }
}

/** The goal that is closest, so there is a reason to start one more game. */
@Composable
private fun CardsRow(
    cards: List<AnimeCard>,
    onClick: () -> Unit,
) {
    val nearest = cards.nearestFirst().firstOrNull()
    LinkRow(
        icon = MangaIcons.Cards,
        iconTint = QuizColors.hintPurple,
        text =
            if (nearest == null) {
                "Открыто карточек: ${cards.count { it.isOpen }}"
            } else {
                "До карточки «${nearest.title}» ещё ${nearest.left} ${plural(nearest.left, "раз", "раза", "раз")}"
            },
        onClick = onClick,
    )
}

@Composable
private fun StreakRow(
    streakDays: Int,
    playedToday: Boolean,
    onClick: () -> Unit,
) {
    LinkRow(
        icon = MangaIcons.Flame,
        iconTint = if (streakDays > 0) QuizColors.streakFire else QuizColors.inkMuted,
        text =
            when {
                streakDays == 0 -> "Сыграй сегодня и начни серию"
                playedToday -> "Серия: ${daysText(streakDays)}. Сегодня засчитано"
                else -> "Серия: ${daysText(streakDays)}"
            },
        onClick = onClick,
    )
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    iconTint: Color,
    text: String,
    onClick: () -> Unit,
) {
    MangaPanel(
        modifier = Modifier.fillMaxWidth(),
        shadowOffset = QuizShadows.small,
        contentPadding = 10.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = QuizColors.ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = MangaIcons.ChevronRight,
                contentDescription = null,
                tint = QuizColors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ModeCard(
    mode: GameMode,
    best: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    SmallCard(
        title = mode.shortLabel,
        subtitle = if (best > 0) "Рекорд: $best" else "Ещё не играл",
        modifier = modifier,
        onClick = onClick,
    ) { ModeIcon(mode, size = 44) }
}

@Composable
private fun DuelCard(
    modifier: Modifier,
    onClick: () -> Unit,
) {
    SmallCard(
        title = "Дуэль",
        subtitle = "С другом по коду",
        modifier = modifier,
        background = QuizColors.hintPurple,
        content = Color.White,
        onClick = onClick,
    ) {
        Icon(imageVector = MangaIcons.Swords, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
    }
}

@Composable
private fun SmallCard(
    title: String,
    subtitle: String,
    modifier: Modifier,
    background: Color = Color.White,
    content: Color = QuizColors.ink,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    MangaPanel(
        modifier = modifier,
        background = background,
        shadowOffset = QuizShadows.medium,
        contentPadding = 10.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            icon()
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title.uppercase(), fontFamily = RussoOneFamily, fontSize = 15.sp, color = content, maxLines = 1)
                Text(text = subtitle, fontSize = 12.sp, lineHeight = 15.sp, color = content.copy(alpha = 0.85f))
            }
        }
    }
}

/** The icon files have an opaque square background, so they are cut to a circle. */
@Composable
private fun ModeIcon(
    mode: GameMode,
    size: Int,
) {
    Image(
        painter = painterResource(id = modeIconRes(mode)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(CircleShape).border(QuizStrokes.regular, QuizColors.ink, CircleShape),
    )
}

private fun modeIconRes(mode: GameMode): Int =
    when (mode) {
        GameMode.EASY -> R.drawable.easy_icon
        GameMode.NORMAL -> R.drawable.normal_icon
        GameMode.RANDOM -> R.drawable.random_icon
        GameMode.SHIT -> R.drawable.hardcore_icon
    }
