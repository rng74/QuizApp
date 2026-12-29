package kz.yers.quiz.ui.composable.screen

import android.app.Activity
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kz.yers.quiz.QuizAppViewModel
import kz.yers.quiz.R
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.AnswerMark
import kz.yers.quiz.model.nearestFirst
import kz.yers.quiz.ui.composable.cards.CardTile
import kz.yers.quiz.ui.composable.manga.AnswerMarks
import kz.yers.quiz.ui.composable.manga.ImpactText
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaChip
import kz.yers.quiz.ui.composable.manga.MangaChipVariant
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.share.ShareResultDialog
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.daysText
import kz.yers.quiz.utils.plural
import kz.yers.quiz.utils.timeToNextDaily

@Composable
fun ResultScreen(
    score: Int,
    needToAskReview: Boolean,
    isNewRecord: Boolean,
    onReviewSuccess: () -> Unit,
    onRestart: () -> Unit,
    modeTint: Color? = null,
    modeDisplayName: String? = null,
    isDaily: Boolean = false,
    coinsEarned: Int = 0,
    streakDays: Int = 0,
    modeBest: Int = 0,
    isModeRecord: Boolean = false,
    marks: List<AnswerMark> = emptyList(),
    cards: List<AnimeCard> = emptyList(),
    onShared: (kind: String) -> Unit = {},
    onPlayAgain: () -> Unit = onRestart,
) {
    // Freeze the result snapshot on first composition. onRestart resets the underlying state
    // (score → 0, isNewRecord → false) before navigation completes, which would otherwise
    // flash a zeroed result. The screen is short-lived so freezing here is safe.
    val frozenScore = remember { score }
    val frozenIsNewRecord = remember { isNewRecord }
    val frozenTint = remember { modeTint ?: QuizColors.tint }
    val frozenModeName = remember { modeDisplayName }
    val frozenMarks = remember { marks }
    val frozenBest = remember { modeBest }
    val frozenCards = remember { cards }
    val frozenModeRecord = remember { isModeRecord }
    val tint = frozenTint
    var showShare by remember { mutableStateOf(false) }
    val correct = frozenMarks.count { it == AnswerMark.CORRECT }
    Column(modifier = Modifier.fillMaxSize().background(QuizColors.paper)) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (frozenIsNewRecord) {
                    Image(
                        modifier = Modifier.height(130.dp).fillMaxWidth(),
                        contentScale = ContentScale.Fit,
                        painter = painterResource(id = R.drawable.burst),
                        contentDescription = null,
                    )
                }
                ImpactText(
                    text =
                        when {
                            frozenIsNewRecord -> "НОВЫЙ РЕКОРД!"
                            isDaily && correct == frozenMarks.size -> "ИДЕАЛЬНО!"
                            isDaily && correct >= QuizAppViewModel.DAILY_SOLVED_MIN -> "ОТЛИЧНО!"
                            isDaily -> "ВЫЗОВ ПРОЙДЕН!"
                            else -> "ИГРА ОКОНЧЕНА!"
                        },
                    style = MaterialTheme.typography.displaySmall,
                    tintColor = tint,
                )
            }

            MangaPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MangaChip(
                        label = if (isDaily) "Дневной вызов" else frozenModeName.orEmpty(),
                        variant = MangaChipVariant.Tint,
                    )
                    Text(
                        text = "ТВОЙ РЕЗУЛЬТАТ",
                        fontFamily = RussoOneFamily,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        color = QuizColors.inkMuted,
                    )
                    Text(
                        text = frozenScore.toString(),
                        fontFamily = RussoOneFamily,
                        fontSize = 64.sp,
                        lineHeight = 64.sp,
                        color = QuizColors.accentBlue,
                    )
                    if (!isDaily && frozenBest > 0) {
                        Text(
                            text =
                                when {
                                    frozenModeRecord -> "Лучший счёт в этом режиме"
                                    frozenScore < frozenBest -> "До рекорда: ${frozenBest - frozenScore}"
                                    else -> "Рекорд: $frozenBest"
                                },
                            fontSize = 14.sp,
                            color = QuizColors.inkMuted,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Угадано $correct из ${frozenMarks.size}",
                        fontFamily = RussoOneFamily,
                        fontSize = 16.sp,
                        color = QuizColors.ink,
                    )
                    AnswerMarks(marks = frozenMarks, cell = 20.dp)
                }
            }

            if (frozenCards.isNotEmpty()) RunCards(frozenCards)

            // Read live, not frozen: the streak and its bonus land a moment after the screen opens.
            val gains =
                listOfNotNull(
                    "+$coinsEarned ${plural(coinsEarned, "монета", "монеты", "монет")}".takeIf { coinsEarned > 0 },
                    "серия ${daysText(streakDays)}".takeIf { streakDays > 0 },
                )
            if (gains.isNotEmpty()) {
                Text(
                    text = gains.joinToString(" · ").replaceFirstChar { it.uppercase() },
                    fontFamily = RussoOneFamily,
                    fontSize = 15.sp,
                    color = QuizColors.ink,
                    textAlign = TextAlign.Center,
                )
            }
            if (isDaily) {
                Text(
                    text = "Следующий вызов через ${timeToNextDaily()}",
                    fontSize = 14.sp,
                    color = QuizColors.inkMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Pinned, so the next game is always one tap away.
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val share: @Composable (MangaButtonVariant, Modifier, Dp) -> Unit = { variant, modifier, height ->
                MangaButton(
                    label = stringResource(R.string.share_button),
                    variant = variant,
                    onClick = { showShare = true },
                    modifier = modifier,
                    minHeight = height,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                )
            }
            val menu: @Composable (Modifier) -> Unit = { modifier ->
                MangaButton(
                    label = stringResource(R.string.back_to_menu),
                    variant = MangaButtonVariant.Ghost,
                    onClick = onRestart,
                    modifier = modifier,
                )
            }
            if (isDaily) {
                share(MangaButtonVariant.Tint, Modifier.fillMaxWidth(), 56.dp)
                menu(Modifier.fillMaxWidth())
            } else {
                MangaButton(
                    label = stringResource(R.string.play_again),
                    onClick = onPlayAgain,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    share(MangaButtonVariant.Ghost, Modifier.weight(1f), 48.dp)
                    menu(Modifier.weight(1f))
                }
            }
        }
    }

    if (showShare) {
        ShareResultDialog(
            score = frozenScore,
            isNewRecord = frozenIsNewRecord,
            modeTint = tint,
            modeDisplayName = if (isDaily) "Дневной вызов" else frozenModeName,
            marks = frozenMarks,
            isDaily = isDaily,
            onShared = onShared,
            onDismiss = { showShare = false },
        )
    }

    if (needToAskReview) {
        val localContext = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val reviewManager = remember { ReviewManagerFactory.create(localContext) }
        LaunchedEffect("") {
            coroutineScope.launch {
                val success = launchInAppReview(localContext as Activity, reviewManager)
                if (success) onReviewSuccess()
            }
        }
    }
}

/** What the run gave to the collection: it stays even after a lost game. */
@Composable
private fun RunCards(cards: List<AnimeCard>) {
    // Just opened, then the nearest ones; those that were open before are no news.
    val opened = cards.filter { it.correctCount == AnimeCard.GOAL }
    val closed = cards.nearestFirst()
    val shown = (opened + closed).take(4)
    if (shown.isEmpty()) return
    val fresh = closed.count { it.correctCount == 1 }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text =
                listOfNotNull(
                    "Открыто карточек: ${opened.size}".takeIf { opened.isNotEmpty() },
                    "новых: $fresh".takeIf { fresh > 0 },
                ).joinToString(" · ").ifEmpty { "Карточки ближе к открытию" }.replaceFirstChar { it.uppercase() },
            fontFamily = RussoOneFamily,
            fontSize = 15.sp,
            color = QuizColors.ink,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.forEach { CardTile(it, Modifier.weight(1f), titleSize = 10.sp) }
            repeat(4 - shown.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

suspend fun launchInAppReview(
    activity: Activity,
    reviewManager: ReviewManager,
): Boolean =
    try {
        val request =
            withContext(Dispatchers.IO) {
                reviewManager.requestReviewFlow().await()
            }
        if (request != null) {
            reviewManager.launchReviewFlow(activity, request).await()
            true
        } else {
            false
        }
    } catch (e: Exception) {
        false
    }
