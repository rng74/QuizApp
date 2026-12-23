package kz.yers.quiz.ui.composable.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.DuelRole
import kz.yers.quiz.model.DuelState
import kz.yers.quiz.ui.composable.manga.ImpactText
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaDialog
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.SpeechBubble
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.duelInviteText
import kz.yers.quiz.utils.shareText

@Composable
fun DuelHandoffScreen(
    state: DuelState,
    onStart: () -> Unit,
    onExit: () -> Unit,
    onCodeShared: () -> Unit = {},
) {
    val context = LocalContext.current
    val isHost = state.role == DuelRole.HOST
    val opponentJoined = state.opponentName != null

    var askLeave by remember { mutableStateOf(false) }
    val leave = { askLeave = true }
    BackHandler { leave() }
    if (askLeave) {
        MangaDialog(
            title = "Выйти из дуэли?",
            body = "Вернуться в эту игру по коду не получится.",
            onDismiss = { askLeave = false },
        ) {
            MangaButton(
                label = "Остаться",
                onClick = { askLeave = false },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 56.dp,
            )
            MangaButton(
                label = "Выйти",
                variant = MangaButtonVariant.Ghost,
                onClick = onExit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (isHost) "Игра создана" else "Ты в игре",
            fontFamily = RussoOneFamily,
            fontSize = 15.sp,
            color = QuizColors.inkMuted,
        )
        Spacer(Modifier.height(8.dp))
        ImpactText(text = "КОД ИГРЫ", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(20.dp))

        MangaPanel(
            modifier = Modifier.fillMaxWidth(),
            shadowOffset = QuizShadows.large,
            contentPadding = 18.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CodeBox(state.code)
                Spacer(Modifier.height(16.dp))
                Text(
                    text =
                        when {
                            !isHost -> "Игра: ${state.opponentName}"
                            opponentJoined -> "Соперник: ${state.opponentName}"
                            else -> "Ждём второго игрока…"
                        },
                    fontFamily = RussoOneFamily,
                    fontSize = 15.sp,
                    color = QuizColors.ink.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SpeechBubble(
            text =
                if (isHost) {
                    "Отправь код другу. Ждать не нужно: сыграй свой раунд, а счёт сравним потом."
                } else {
                    "У тебя те же ${state.totalQuestions} треков, что и у соперника. Поехали!"
                },
        )
        Spacer(Modifier.height(28.dp))

        if (isHost) {
            MangaButton(
                label = "Отправить код другу",
                variant = if (opponentJoined) MangaButtonVariant.Ghost else MangaButtonVariant.Tint,
                onClick = {
                    shareCode(context, state.code)
                    onCodeShared()
                },
                modifier = Modifier.fillMaxWidth(),
                minHeight = 56.dp,
            )
            Spacer(Modifier.height(12.dp))
        }
        MangaButton(
            label = "НАЧАТЬ РАУНД",
            variant = if (isHost && !opponentJoined) MangaButtonVariant.Ghost else MangaButtonVariant.Tint,
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 56.dp,
        )
        Spacer(Modifier.height(12.dp))
        MangaButton(
            label = "ВЫЙТИ",
            variant = MangaButtonVariant.Ghost,
            onClick = leave,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
        )
    }
}

@Composable
private fun CodeBox(code: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(QuizColors.ink)
                .border(QuizStrokes.panel, QuizColors.ink, shape)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Always whole: a code with its last letter cut off looks like a valid one. The widest
        // letters take about one em, and the size doesn't follow the system font scale.
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val spacing = 4.dp
            val letter = minOf(38.dp, (maxWidth - spacing * code.length) / code.length.coerceAtLeast(1))
            with(LocalDensity.current) {
                Text(
                    text = code,
                    fontFamily = RussoOneFamily,
                    fontSize = letter.toSp(),
                    lineHeight = letter.toSp() * 1.2f,
                    letterSpacing = spacing.toSp(),
                    maxLines = 1,
                    softWrap = false,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun shareCode(
    context: Context,
    code: String,
) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
        ?.setPrimaryClip(ClipData.newPlainText("duel code", code))
    shareText(context = context, text = duelInviteText(code), chooserTitle = "Поделиться кодом")
}
