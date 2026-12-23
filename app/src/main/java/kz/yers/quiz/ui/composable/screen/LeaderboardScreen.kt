package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.LeaderboardEntry
import kz.yers.quiz.model.LeaderboardUiState
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily

@Composable
fun LeaderboardScreen(
    state: LeaderboardUiState,
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    onRetry: () -> Unit,
    onPlay: (GameMode) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // One board per mode — an Easy run shouldn't outrank a Hardcore one.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameMode.entries.forEach { mode ->
                ModeChip(
                    label = mode.shortLabel,
                    selected = mode == selectedMode,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (state) {
            LeaderboardUiState.Loading -> LoadingPanel()
            LeaderboardUiState.Offline -> OfflinePanel(onRetry = onRetry)
            is LeaderboardUiState.Loaded -> LoadedContent(state, onPlay = { onPlay(selectedMode) })
        }
    }
}

@Composable
private fun LoadingPanel() {
    Box(
        modifier = Modifier.fillMaxWidth().height(220.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = QuizColors.tint, strokeWidth = 3.dp)
    }
}

@Composable
private fun OfflinePanel(onRetry: () -> Unit) {
    OffsetShadowBox(
        modifier = Modifier.fillMaxWidth(),
        background = Color.White,
        shadowOffset = QuizShadows.small,
        radius = 12.dp,
        border = QuizStrokes.panel,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Топ недоступен",
                fontFamily = RussoOneFamily,
                fontSize = 16.sp,
                color = QuizColors.ink,
            )
            Text(
                text = "Нет соединения. Проверь интернет и попробуй снова.",
                fontSize = 13.sp,
                color = QuizColors.inkMuted,
                textAlign = TextAlign.Center,
            )
            MangaButton(
                label = "ОБНОВИТЬ",
                variant = MangaButtonVariant.Tint,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LoadedContent(
    state: LeaderboardUiState.Loaded,
    onPlay: () -> Unit,
) {
    if (state.myRank == null) {
        MangaPanel(modifier = Modifier.fillMaxWidth(), background = QuizColors.paper2, shadowOffset = QuizShadows.small) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text =
                        if (state.rows.isEmpty()) {
                            "В этом режиме ещё никто не сыграл. Будь первым!"
                        } else {
                            "Тебя тут пока нет. Сыграй в этом режиме, чтобы попасть в топ."
                        },
                    fontSize = 15.sp,
                    color = QuizColors.ink,
                )
                MangaButton(label = "Играть", onClick = onPlay, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.rows.forEach { LeaderboardRow(it) }
        // Below the part of the board that is shown: still show the player where they stand.
        if (state.myRank != null && state.rows.none { it.isYou }) {
            Text(
                text = "⋯",
                fontSize = 20.sp,
                color = QuizColors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            LeaderboardRow(
                LeaderboardEntry(rank = state.myRank, name = "", mode = "", score = state.myScore, isYou = true),
            )
        }
        if (state.totalPlayers > 0) {
            Text(
                text = "Всего игроков: ${state.totalPlayers}",
                fontSize = 13.sp,
                color = QuizColors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(QuizRadii.pill)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) QuizColors.ink else Color.White)
                .border(QuizStrokes.regular, QuizColors.ink, shape)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        Text(
            text = label.uppercase(),
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            color = if (selected) Color.White else QuizColors.ink,
        )
    }
}

@Composable
private fun LeaderboardRow(row: LeaderboardEntry) {
    OffsetShadowBox(
        modifier = Modifier.fillMaxWidth(),
        background = if (row.isYou) QuizColors.tintGlow else Color.White,
        shadowOffset = QuizShadows.small,
        radius = QuizRadii.button,
        border = if (row.isYou) QuizStrokes.hero else QuizStrokes.regular,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RankDisc(row.rank)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (row.isYou) listOf("Ты", row.name).filter { it.isNotBlank() }.joinToString(" · ") else row.name,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = QuizColors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = row.score.toString(),
                fontFamily = RussoOneFamily,
                fontSize = 20.sp,
                color = QuizColors.ink,
            )
        }
    }
}

@Composable
private fun RankDisc(rank: Int) {
    val gradient =
        when (rank) {
            1 -> Brush.linearGradient(listOf(QuizColors.gold, QuizColors.goldDeep))
            2 -> Brush.linearGradient(listOf(QuizColors.silver, QuizColors.silverDeep))
            3 -> Brush.linearGradient(listOf(QuizColors.bronze, QuizColors.bronzeDeep))
            else -> Brush.linearGradient(listOf(QuizColors.paper2, QuizColors.paper2))
        }
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(gradient)
                .border(QuizStrokes.regular, QuizColors.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rank.toString(),
            fontFamily = RussoOneFamily,
            fontSize = if (rank < 1000) 14.sp else 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            color = if (rank == 3) Color.White else QuizColors.ink,
        )
    }
}

/** Bordered surface with an offset rectangle ink shadow (shared manga chrome). */
@Composable
private fun OffsetShadowBox(
    modifier: Modifier = Modifier,
    background: Color = Color.White,
    shadowOffset: Dp = QuizShadows.small,
    radius: Dp = QuizRadii.button,
    border: Dp = QuizStrokes.regular,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier =
            modifier
                .padding(end = shadowOffset, bottom = shadowOffset)
                .drawBehind {
                    val o = shadowOffset.toPx()
                    val r = radius.toPx()
                    drawRoundRect(
                        color = QuizColors.ink,
                        topLeft = Offset(o, o),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(r, r),
                    )
                }
                .clip(shape)
                .background(background)
                .border(border, QuizColors.ink, shape),
    ) {
        content()
    }
}
