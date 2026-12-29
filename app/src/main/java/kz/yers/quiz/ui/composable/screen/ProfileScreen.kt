package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kz.yers.quiz.model.AchievementId
import kz.yers.quiz.model.AchievementVariant
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.ProfileState
import kz.yers.quiz.model.RecentGame
import kz.yers.quiz.model.nearestFirst
import kz.yers.quiz.ui.composable.cards.CardTile
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaDialog
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.SpeedLines
import kz.yers.quiz.ui.composable.manga.icon
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.daysText

private val BadgeGlyphStyle =
    TextStyle(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle =
            LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
    )

@Composable
fun ProfileScreen(
    state: ProfileState,
    onOpenFriends: () -> Unit,
    onPlay: () -> Unit = {},
    onEditName: () -> Unit = {},
    cards: List<AnimeCard> = emptyList(),
    onOpenCards: () -> Unit = {},
) {
    var openBadge by remember { mutableStateOf<AchievementId?>(null) }
    openBadge?.let { BadgeDialog(it, state, onDismiss = { openBadge = null }) }
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper),
    ) {
        item {
            ProfileHeader(state = state, onEditName = onEditName)
        }
        item {
            Spacer(Modifier.height(0.dp))
            // Intentional overlap into the header. Keep in sync with ProfileHeader bottom padding (60.dp) if either changes.
            ProfileStatsRow(state = state, modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-44).dp))
        }
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-28).dp)) {
                MangaButton(
                    label = "Друзья",
                    variant = MangaButtonVariant.Ghost,
                    onClick = onOpenFriends,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 48.dp,
                )
            }
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SectionTitle("Карточки аниме · открыто ${cards.count { it.isOpen }}")
                Spacer(Modifier.height(10.dp))
                CardsPreview(cards, onOpenCards)
                Spacer(Modifier.height(20.dp))
                SectionTitle("Достижения · ${state.unlockedBadges.size} / ${AchievementId.entries.size}")
                Spacer(Modifier.height(10.dp))
                BadgeGrid(unlocked = state.unlockedBadges, onOpen = { openBadge = it })
                Spacer(Modifier.height(20.dp))
                SectionTitle("Недавние игры")
                Spacer(Modifier.height(8.dp))
                if (state.recentGames.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = MangaIcons.Trophy,
                            contentDescription = null,
                            tint = QuizColors.inkMuted,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Здесь появятся твои игры",
                            fontSize = 14.sp,
                            color = QuizColors.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        MangaButton(label = "Играть", onClick = onPlay, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    state.recentGames.forEach { row ->
                        RecentRow(row)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    state: ProfileState,
    onEditName: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(QuizColors.ink, QuizColors.profileHeaderEnd),
                    ),
                )
                .drawBehind {
                    val s = QuizStrokes.panel.toPx()
                    drawLine(
                        color = QuizColors.ink,
                        start = Offset(0f, size.height - s / 2f),
                        end = Offset(size.width, size.height - s / 2f),
                        strokeWidth = s,
                    )
                },
    ) {
        SpeedLines(
            modifier = Modifier.fillMaxSize(),
            color = Color.White,
            opacity = 0.18f,
            angleDegrees = 85f,
            spacingPx = 26f,
            strokeWidthPx = 1.4f,
        )
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 60.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(initial = state.userName.firstOrNull()?.uppercaseChar()?.toString() ?: "?")
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.userName,
                        color = Color.White,
                        fontFamily = RussoOneFamily,
                        fontSize = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Изменить имя",
                        color = QuizColors.tint,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier =
                            Modifier
                                .clickable(role = Role.Button, onClick = onEditName)
                                .heightIn(min = 48.dp)
                                .wrapContentHeight()
                                .padding(end = 16.dp),
                    )
                    Text(
                        text = "Уровень ${state.level} · ${levelTitle(state.level)}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            XpBar(
                xp = state.xp,
                xpForNext = state.xpForNextLevel,
                level = state.level,
            )
        }
    }
}

private const val MAX_LEVEL = 25

@Composable
private fun XpBar(
    xp: Int,
    xpForNext: Int,
    level: Int,
) {
    val atMax = level >= MAX_LEVEL
    val progress =
        when {
            atMax -> 1f
            xpForNext == 0 -> 0f
            else -> (xp.toFloat() / xpForNext.toFloat()).coerceIn(0f, 1f)
        }
    val shape = RoundedCornerShape(QuizRadii.pill)
    Column {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.18f)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction = progress)
                        .height(10.dp)
                        .clip(shape)
                        .background(QuizColors.tint),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (atMax) "Максимальный уровень" else "До уровня ${level + 1}: $xp из $xpForNext XP",
            color = Color.White.copy(alpha = 0.85f),
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
private fun Avatar(initial: String) {
    Box(
        modifier =
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(QuizColors.tint, QuizColors.streakFire),
                    ),
                )
                .border(3.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            fontFamily = RussoOneFamily,
            fontSize = 36.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
            style = BadgeGlyphStyle,
        )
    }
}

@Composable
private fun ProfileStatsRow(
    state: ProfileState,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("игр", state.totalGames.toString(), modifier = Modifier.weight(1f))
        StatTile("точность", "${state.accuracyPct}%", modifier = Modifier.weight(1f))
        StatTile(
            label = "серия",
            value = state.currentStreakDays.toString(),
            modifier = Modifier.weight(1f),
            trailingIcon = MangaIcons.Flame,
            trailingIconTint = QuizColors.streakFire,
        )
        StatTile("рекорд", state.highScore.toString(), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier,
    trailingIcon: ImageVector? = null,
    trailingIconTint: Color = QuizColors.ink,
) {
    val shape = RoundedCornerShape(QuizRadii.card)
    Box(
        modifier =
            modifier
                .padding(end = QuizShadows.small, bottom = QuizShadows.small)
                .drawBehind {
                    val o = QuizShadows.small.toPx()
                    val r = QuizRadii.card.toPx()
                    drawRoundRect(
                        color = QuizColors.ink,
                        topLeft = Offset(o, o),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(r, r),
                    )
                }
                .clip(shape)
                .background(Color.White)
                .border(QuizStrokes.panel, QuizColors.ink, shape)
                .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    fontFamily = RussoOneFamily,
                    fontSize = 20.sp,
                    maxLines = 1,
                    color = QuizColors.ink,
                )
                if (trailingIcon != null) {
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = trailingIconTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = label,
                fontSize = 12.sp,
                maxLines = 1,
                color = QuizColors.inkMuted,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = RussoOneFamily,
        fontSize = 14.sp,
        letterSpacing = 1.5.sp,
        color = QuizColors.ink,
    )
}

/** The three cards closest to opening; once all are open, the latest ones. */
@Composable
private fun CardsPreview(
    cards: List<AnimeCard>,
    onOpen: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (cards.isEmpty()) {
            Text(
                text = "Угадывай аниме и собирай их карточки. Узнал ${AnimeCard.GOAL} раза, и постер открыт.",
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = QuizColors.inkMuted,
            )
        } else {
            val shown = (cards.nearestFirst() + cards.filter { it.isOpen }.sortedByDescending { it.updatedAt }).take(3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { CardTile(it, Modifier.weight(1f), onClick = onOpen) }
                repeat(3 - shown.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        MangaButton(
            label = if (cards.isEmpty()) "Что это такое" else "Все карточки · ${cards.size}",
            variant = MangaButtonVariant.Ghost,
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
        )
    }
}

@Composable
private fun BadgeGrid(
    unlocked: Set<AchievementId>,
    onOpen: (AchievementId) -> Unit,
) {
    val all = AchievementId.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        all.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { id ->
                    Badge(id = id, unlocked = id in unlocked, onClick = { onOpen(id) }, modifier = Modifier.weight(1f))
                }
                repeat(4 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Badge(
    id: AchievementId,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(QuizRadii.button)
    val (bg, content) =
        if (!unlocked) {
            QuizColors.paper2 to QuizColors.inkMuted
        } else {
            when (id.variant) {
                AchievementVariant.Gold -> QuizColors.coinDeep to QuizColors.ink
                AchievementVariant.Silver -> QuizColors.badgeSilver to QuizColors.ink
                AchievementVariant.Fire -> QuizColors.streakFire to QuizColors.ink
                AchievementVariant.Purple -> QuizColors.hintPurple to Color.White
                AchievementVariant.Regular -> Color.White to QuizColors.ink
            }
        }
    Box(
        modifier =
            modifier
                .padding(end = QuizShadows.small, bottom = QuizShadows.small)
                .drawBehind {
                    val o = QuizShadows.small.toPx()
                    val r = QuizRadii.button.toPx()
                    drawRoundRect(
                        color = QuizColors.ink,
                        topLeft = Offset(o, o),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(r, r),
                    )
                }
                .clip(shape)
                .background(bg)
                .border(QuizStrokes.regular, QuizColors.ink, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { stateDescription = if (unlocked) "получено" else "не получено" },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = id.icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = id.title,
                fontFamily = RussoOneFamily,
                fontSize = 11.sp,
                color = content,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BadgeDialog(
    id: AchievementId,
    state: ProfileState,
    onDismiss: () -> Unit,
) {
    val progress =
        when (id) {
            AchievementId.TopRanked -> "Твой рекорд: ${state.highScore}"
            AchievementId.Streak7, AchievementId.Streak30 -> "Сейчас серия: ${daysText(state.currentStreakDays)}"
            AchievementId.Played10, AchievementId.Played100 -> "Сыграно: ${state.totalGames}"
            else -> null
        }
    val unlocked = id in state.unlockedBadges
    MangaDialog(
        title = id.title,
        body = listOfNotNull(id.condition + ".", if (unlocked) "Получено!" else progress).joinToString("\n"),
        onDismiss = onDismiss,
    ) {
        MangaButton(label = "Понятно", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecentRow(row: RecentGame) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeDot(row.mode)
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text =
                    (row.mode?.shortLabel ?: "Дневной") +
                        if (row.answered > 0) " · угадано ${row.correct} из ${row.answered}" else "",
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = QuizColors.ink,
            )
            Text(
                text = formatRelativeDate(row.createdAt),
                fontSize = 12.sp,
                color = QuizColors.inkMuted,
            )
        }
        Text(
            text = row.score.toString(),
            fontFamily = RussoOneFamily,
            fontSize = 18.sp,
            color = QuizColors.ink,
        )
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(QuizColors.ink.copy(alpha = 0.12f)),
    )
}

@Composable
private fun ModeDot(mode: GameMode?) {
    val shape = RoundedCornerShape(QuizRadii.card)
    val color = mode?.tint ?: QuizColors.tint
    val icon = mode?.icon ?: MangaIcons.Daily
    Box(
        modifier =
            Modifier
                .size(32.dp)
                .clip(shape)
                .background(color)
                .border(QuizStrokes.regular, QuizColors.ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun levelTitle(level: Int): String =
    when {
        level >= 20 -> "Мастер"
        level >= 10 -> "Знаток"
        level >= 5 -> "Любитель"
        else -> "Новичок"
    }

private fun formatRelativeDate(epochMs: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> {
            val fmt = SimpleDateFormat("d MMM", Locale.forLanguageTag("ru"))
            fmt.format(Date(epochMs))
        }
    }
}
