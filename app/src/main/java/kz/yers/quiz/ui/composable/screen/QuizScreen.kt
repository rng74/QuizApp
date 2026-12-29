package kz.yers.quiz.ui.composable.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kz.yers.quiz.BASE_URL
import kz.yers.quiz.QuizAppViewModel
import kz.yers.quiz.R
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.HintInventory
import kz.yers.quiz.model.HintType
import kz.yers.quiz.model.LocalA11y
import kz.yers.quiz.model.QuestionHintState
import kz.yers.quiz.model.QuizQuestion
import kz.yers.quiz.ui.composable.AudioPlayer
import kz.yers.quiz.ui.composable.BlurredImage
import kz.yers.quiz.ui.composable.hints.HintBar
import kz.yers.quiz.ui.composable.hints.RewardedAdEffect
import kz.yers.quiz.ui.composable.manga.ImpactText
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaDialog
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.mangaClickable
import kz.yers.quiz.ui.composable.manga.mangaPressNudge
import kz.yers.quiz.ui.composable.manga.mangaPressShadow
import kz.yers.quiz.ui.composable.manga.rememberMangaPressState
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.ui.theme.bodyFontFamily
import kz.yers.quiz.ui.theme.bodyScale
import kz.yers.quiz.ui.theme.errorColor
import kz.yers.quiz.ui.theme.successColor
import kz.yers.quiz.utils.SoundManager
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.compose.OnParticleSystemUpdateListener
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.PartySystem
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun QuizScreen(
    question: QuizQuestion,
    userAnswer: String?,
    timeRemaining: Long,
    maxTime: Long,
    score: Int,
    questionNumber: Int,
    correctInRow: Int = 0,
    lastPoints: Int = 0,
    answeredCard: AnimeCard? = null,
    isPosterEnabled: Boolean,
    totalQuestions: Int = 30,
    modeTint: Color? = null,
    hintsAvailable: Boolean = false,
    hintInventory: HintInventory = HintInventory(),
    questionHintState: QuestionHintState = QuestionHintState(),
    pendingAdType: HintType? = null,
    // null = no lives in this run (daily).
    lives: Int? = null,
    maxLives: Int = 3,
    reviveOffered: Boolean = false,
    reviveAdPending: Boolean = false,
    onAnswerSelected: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onPlaybackReady: (QuizQuestion) -> Unit,
    onPlaybackFailed: (QuizQuestion, reason: String) -> Unit = { _, _ -> },
    // Answers unlock once the track is playing; until then the clock stands still too.
    trackReady: Boolean = true,
    trackProblem: Boolean = false,
    trackAttempt: Int = 0,
    // Daily and duel: the track can't be replaced, but the run can go on without it.
    trackSetFixed: Boolean = false,
    onRetryTrack: () -> Unit = {},
    onPlayWithoutTrack: () -> Unit = {},
    onFinishWithoutTrack: () -> Unit = {},
    quitWarning: String = "Прогресс не сохранится.",
    quitIsFree: Boolean = false,
    exitAsked: Boolean = false,
    onAskExit: () -> Unit = {},
    onDismissExit: () -> Unit = {},
    onUseHint: (HintType) -> Unit = {},
    onRequestAd: (HintType) -> Unit = {},
    onAdComplete: () -> Unit = {},
    onAdCancel: (unavailable: Boolean) -> Unit = {},
    onClose: () -> Unit = {},
    onAcceptRevive: () -> Unit = {},
    onDeclineRevive: () -> Unit = {},
    onReviveAdResult: (earned: Boolean) -> Unit = {},
) {
    // System back during a run mirrors the × button: confirm before forfeiting.
    BackHandler(enabled = !exitAsked) { onAskExit() }
    val tint = modeTint ?: QuizColors.tint
    val a11y = LocalA11y.current
    val haptic = LocalHapticFeedback.current
    val correctSurface = successColor()
    val errorSurface = errorColor()
    // The hints appear right where "Дальше" was: a double tap on it must not spend one.
    var hintsArmed by remember(question) { mutableStateOf(false) }
    LaunchedEffect(question) {
        delay(DOUBLE_TAP_MS)
        hintsArmed = true
    }
    val timerProgress by remember(timeRemaining) {
        mutableFloatStateOf(timeRemaining / maxTime.toFloat())
    }
    val isTimerCritical = timeRemaining < 3_000L
    val timerColor = if (isTimerCritical) errorSurface else tint

    var previousScore by remember { mutableIntStateOf(score) }
    val scale = remember { Animatable(1f) }

    val shakeAnim = remember { Animatable(0f) }

    val isCorrect = userAnswer != null && userAnswer == question.correctAnswer.titleRu
    val isWrong = userAnswer != null && !isCorrect

    LaunchedEffect(userAnswer) {
        if (isCorrect) {
            SoundManager.playCorrectAnswer()
            if (!a11y.reduceMotion) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else if (isWrong && !a11y.reduceMotion) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            shakeAnim.snapTo(0f)
            shakeAnim.animateTo(
                targetValue = 0f,
                animationSpec =
                    keyframes {
                        durationMillis = 300
                        -16f at 0
                        16f at 50
                        -12f at 100
                        12f at 150
                        -6f at 200
                        6f at 250
                        0f at 300
                    },
            )
        }
    }
    LaunchedEffect(score) {
        if (score > previousScore && !a11y.reduceMotion) {
            scale.animateTo(1.5f, animationSpec = tween(durationMillis = 300))
            scale.animateTo(1f, animationSpec = tween(durationMillis = 300))
            previousScore = score
        } else if (score > previousScore) {
            previousScore = score
        }
    }

    // Keeps playing through the answer reveal: hearing the track while its title shows is the
    // payoff. The game moves on with the button, never on clip end.
    AudioPlayer(
        url = BASE_URL + question.correctAnswer.songLink,
        attempt = trackAttempt,
        paused = pendingAdType != null || reviveAdPending || (exitAsked && !trackSetFixed),
        onPlaybackReady = { onPlaybackReady(question) },
        onPlaybackFailed = { reason -> onPlaybackFailed(question, reason) },
    )

    Box(modifier = Modifier.fillMaxSize().background(QuizColors.paper)) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            // On its side a phone has no height to spare: everything goes into one row.
            val wide = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
            val progress: @Composable RowScope.() -> Unit = {
                if (lives != null) LivesIndicator(lives = lives, maxLives = maxLives)
                Text(
                    text = "${questionNumber.coerceAtMost(totalQuestions)} / $totalQuestions",
                    fontFamily = RussoOneFamily,
                    fontSize = 14.sp,
                    color = QuizColors.inkMuted,
                )
            }
            val points: @Composable RowScope.() -> Unit = {
                if (correctInRow >= HOT_STREAK) HotStreak(correctInRow)
                ScoreChip(score = score, tint = tint, modifier = Modifier.scale(scale.value))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = if (wide) 4.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CloseButton(onClick = onAskExit)
                if (wide) progress()
                TimerBar(progress = timerProgress, color = timerColor, modifier = Modifier.weight(1f))
                SecondsLeft(
                    timeRemaining = timeRemaining,
                    critical = isTimerCritical,
                    pulse = userAnswer == null && !a11y.reduceMotion,
                )
                if (wide) points()
            }
            if (!wide) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    progress()
                    Spacer(Modifier.weight(1f))
                    points()
                }
            }
            val hints: @Composable (Modifier) -> Unit = { hintsModifier ->
                HintBar(
                    fiftyFiftyCount = hintInventory.fiftyFifty,
                    revealCount = hintInventory.revealLetter,
                    skipCount = hintInventory.skip,
                    fiftyFiftyDisabled = questionHintState.fiftyFiftyUsed || !trackReady || !hintsArmed,
                    revealDisabled = questionHintState.revealUsed || !trackReady || !hintsArmed,
                    skipDisabled = !hintsArmed,
                    onUseHint = onUseHint,
                    onRequestAd = onRequestAd,
                    modifier = hintsModifier,
                )
            }
            val letter = questionHintState.revealedFirstLetter?.let { stringResource(R.string.hint_revealed_letter, it) }
            QuizBody(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                poster = { posterModifier, hintsOnPoster ->
                    PosterPanel(
                        question = question,
                        userAnswer = userAnswer,
                        lastPoints = lastPoints,
                        card = answeredCard,
                        isPosterEnabled = isPosterEnabled,
                        loading = !trackReady && !trackProblem,
                        caption = if (hintsAvailable) letter.takeUnless { hintsOnPoster } else QUESTION,
                        hints = hints.takeIf { hintsOnPoster && hintsAvailable },
                        firstLetter = questionHintState.revealedFirstLetter.takeIf { hintsOnPoster },
                        modifier = posterModifier,
                    )
                },
                action = { hintsOnPoster ->
                    // Kept for "Дальше" from the start, so the answers never move.
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (userAnswer != null) {
                            if (!reviveOffered && !reviveAdPending) {
                                val runContinues = (isCorrect || lives == null || lives > 0) && questionNumber < totalQuestions
                                NextButton(
                                    label = stringResource(if (runContinues) R.string.next_question else R.string.check_results),
                                    onClick = onNextQuestion,
                                )
                            }
                        } else if (hintsAvailable && hintsOnPoster) {
                            Text(text = QUESTION, fontFamily = RussoOneFamily, fontSize = 18.sp, color = QuizColors.ink)
                        } else if (hintsAvailable) {
                            hints(Modifier)
                        }
                    }
                },
                answers = { compact ->
                    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                        question.options.forEach { option ->
                            val optionCorrect = userAnswer != null && option == question.correctAnswer.titleRu
                            val optionSelectedWrong = userAnswer != null && userAnswer == option && !optionCorrect
                            val eliminated = userAnswer == null && option in questionHintState.eliminatedOptions
                            OptionTile(
                                text = option,
                                minHeight = if (compact) 48.dp else 52.dp,
                                modifier =
                                    if (optionSelectedWrong) {
                                        Modifier.offset { IntOffset(shakeAnim.value.roundToInt(), 0) }
                                    } else {
                                        Modifier
                                    },
                                highlight =
                                    when {
                                        optionCorrect -> correctSurface
                                        optionSelectedWrong -> errorSurface
                                        else -> null
                                    },
                                iconGlyph =
                                    when {
                                        optionCorrect -> "✓"
                                        optionSelectedWrong || eliminated -> "✕"
                                        else -> null
                                    },
                                enabled = userAnswer == null && trackReady && !eliminated,
                                dimmed = eliminated || (userAnswer != null && !optionCorrect && !optionSelectedWrong),
                                onClick = { onAnswerSelected(option) },
                            )
                        }
                    }
                },
            )
        }

        if (isCorrect && !a11y.reduceMotion) {
            KonfettiView(
                modifier = Modifier.fillMaxSize(),
                parties =
                    listOf(
                        Party(
                            speed = 0f,
                            maxSpeed = 30f,
                            damping = 0.9f,
                            spread = 360,
                            colors = listOf(0xfce18a, 0xff726d, 0xf4306d, 0xb48def),
                            emitter = Emitter(duration = 100, TimeUnit.MILLISECONDS).max(100),
                            position = Position.Relative(0.5, 0.3),
                        ),
                    ),
                updateListener =
                    object : OnParticleSystemUpdateListener {
                        override fun onParticleSystemEnded(
                            system: PartySystem,
                            activeSystems: Int,
                        ) {
                        }
                    },
            )
        }

        RewardedAdEffect(
            active = pendingAdType != null,
            placement = "hint",
            onReward = onAdComplete,
            onDismiss = onAdCancel,
        )
        RewardedAdEffect(
            active = reviveAdPending,
            placement = "revive",
            onReward = { onReviveAdResult(true) },
            onDismiss = { onReviveAdResult(false) },
        )

        if (reviveOffered) {
            // It opens over the button just tapped: a double tap must neither end the run nor start an ad.
            var armed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(DOUBLE_TAP_MS)
                armed = true
            }
            MangaDialog(
                title = "Жизни кончились",
                body = "Посмотри рекламу и продолжи с того же места. Счёт сохранится.",
                onDismiss = { if (armed) onDeclineRevive() },
                closeOnTapOutside = false,
            ) {
                MangaButton(
                    label = "+1 жизнь за рекламу",
                    onClick = { if (armed) onAcceptRevive() },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp,
                )
                MangaButton(
                    label = "Завершить",
                    variant = MangaButtonVariant.Ghost,
                    onClick = { if (armed) onDeclineRevive() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (trackProblem && !exitAsked) {
            MangaDialog(
                title = "Трек не загрузился",
                body = "Проверь интернет и попробуй ещё раз. Штрафа за это нет.",
                onDismiss = onAskExit,
                closeOnTapOutside = false,
            ) {
                MangaButton(
                    label = "Повторить",
                    onClick = onRetryTrack,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp,
                )
                if (trackSetFixed) {
                    MangaButton(
                        label = "Играть без звука",
                        variant = MangaButtonVariant.Ghost,
                        onClick = onPlayWithoutTrack,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MangaButton(
                        label = "Выйти",
                        variant = MangaButtonVariant.Ghost,
                        onClick = if (quitIsFree) onClose else onAskExit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    MangaButton(
                        label = "Завершить",
                        variant = MangaButtonVariant.Ghost,
                        onClick = onFinishWithoutTrack,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (exitAsked) {
            MangaDialog(title = "Выйти из игры?", body = quitWarning, onDismiss = onDismissExit) {
                MangaButton(
                    label = "Остаться",
                    onClick = onDismissExit,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 56.dp,
                )
                MangaButton(
                    label = "Выйти",
                    variant = MangaButtonVariant.Ghost,
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private const val QUESTION = "Из какого аниме этот трек?"

/** Right answers in a row that count as a hot streak. */
private const val HOT_STREAK = 3
private const val BIG_FEEDBACK_MS = 800L
private const val DOUBLE_TAP_MS = 500L
private val MIN_POSTER_HEIGHT = 48.dp

/** The hint buttons lie on the poster and must fit in it. */
private val MIN_POSTER_WITH_HINTS = 76.dp
private val ANSWERS_GAP = 6.dp

/** The strip at the bottom of the poster taken by the hint buttons. */
private val HINTS_HEIGHT = 64.dp

/** On a poster lower than this the title gets one line, or it would run into the verdict. */
private val LOW_POSTER_HEIGHT = 130.dp

/** From this height there is room for a big first letter above the hint buttons. */
private val LETTER_POSTER_HEIGHT = 170.dp

/** Lower still (split screen) there is room for the title only; the answers show the verdict. */
private val TINY_POSTER_HEIGHT = 76.dp

/** Below this the rows get tighter, so that the poster and all four answers still fit. */
private val COMPACT_BODY_HEIGHT = 440.dp

/** On its side the poster is lower, but it has a column of its own. */
private val WIDE_HINTS_BODY_HEIGHT = 200.dp

/** Lower still the answers have to scroll: no height is spent on setting the slot apart. */
private val TINY_BODY_HEIGHT = 360.dp

/**
 * Poster on top, then the answers, then the "Дальше" slot at the very bottom, set apart from the
 * answers. The hints lie on the poster, next to where the player looks; when it is too low for
 * them (`hintsOnPoster` is false), they go to the slot. The poster takes whatever height is left. The slot is never scrolled away: when
 * even the smallest poster doesn't fit (split screen, huge fonts), only the answers scroll. On a
 * wide screen the poster and the slot stand on the left, the answers on the right.
 */
@Composable
private fun QuizBody(
    poster: @Composable (Modifier, hintsOnPoster: Boolean) -> Unit,
    action: @Composable (hintsOnPoster: Boolean) -> Unit,
    answers: @Composable (compact: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val compact = maxHeight < COMPACT_BODY_HEIGHT
        val slotGap =
            when {
                maxHeight < TINY_BODY_HEIGHT -> 4.dp
                compact -> 8.dp
                else -> 14.dp
            }
        val wide = maxWidth > maxHeight
        val hintsOnPoster = maxHeight >= if (wide) WIDE_HINTS_BODY_HEIGHT else COMPACT_BODY_HEIGHT
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    poster(Modifier.weight(1f).fillMaxWidth(), hintsOnPoster)
                    Box(Modifier.padding(top = slotGap)) { action(hintsOnPoster) }
                }
                Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { answers(compact) }
            }
        } else {
            Layout(
                content = {
                    poster(Modifier, hintsOnPoster)
                    Box(modifier = Modifier.padding(top = ANSWERS_GAP).verticalScroll(rememberScrollState())) { answers(compact) }
                    Box(Modifier.padding(top = slotGap)) { action(hintsOnPoster) }
                },
            ) { (posterItem, answersItem, actionItem), constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val slot = actionItem.measure(constraints.copy(minHeight = 0))
                val free = (height - slot.height).coerceAtLeast(0)
                val posterHeight =
                    (free - answersItem.maxIntrinsicHeight(width))
                        .coerceAtLeast((if (hintsOnPoster) MIN_POSTER_WITH_HINTS else MIN_POSTER_HEIGHT).roundToPx())
                        .coerceAtMost(free)
                val top = posterItem.measure(Constraints.fixed(width, posterHeight))
                val middle = answersItem.measure(Constraints(width, width, 0, free - posterHeight))
                layout(width, height) {
                    top.place(0, 0)
                    middle.place(0, posterHeight)
                    slot.place(0, height - slot.height)
                }
            }
        }
    }
}

/**
 * The one thing to do after an answer. Ink, because no answer is ever filled with it: the mode
 * colors get too close to the green and red of the answers. It slides in to catch the eye.
 */
@Composable
private fun NextButton(
    label: String,
    onClick: () -> Unit,
) {
    val reduceMotion = LocalA11y.current.reduceMotion
    val entrance = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(durationMillis = 220)) }
    MangaButton(
        label = label,
        variant = MangaButtonVariant.Ink,
        onClick = onClick,
        modifier =
            Modifier.fillMaxWidth().graphicsLayer {
                translationY = (1f - entrance.value) * size.height
                alpha = entrance.value
            },
        minHeight = 56.dp,
        trailingIcon = {
            Icon(imageVector = MangaIcons.Forward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        },
    )
}

@Composable
private fun PosterPanel(
    question: QuizQuestion,
    userAnswer: String?,
    lastPoints: Int,
    isPosterEnabled: Boolean,
    loading: Boolean,
    caption: String?,
    hints: (@Composable (Modifier) -> Unit)?,
    firstLetter: String?,
    card: AnimeCard?,
    modifier: Modifier = Modifier,
) {
    val answered = userAnswer != null
    val correct = userAnswer == question.correctAnswer.titleRu
    val color = if (correct) successColor() else errorColor()
    val reduceMotion = LocalA11y.current.reduceMotion
    // The verdict first fills the poster, then shrinks to a stamp so the poster can be seen.
    var bigFeedback by remember(question) { mutableStateOf(true) }
    LaunchedEffect(question, answered) {
        if (answered) {
            delay(BIG_FEEDBACK_MS)
            bigFeedback = false
        }
    }
    MangaPanel(
        modifier = modifier,
        contentPadding = 0.dp,
        shadowOffset = QuizShadows.medium,
        background = QuizColors.posterPlaceholder,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val lowPoster = maxHeight < LOW_POSTER_HEIGHT
            val tinyPoster = maxHeight < TINY_POSTER_HEIGHT
            if (isPosterEnabled) {
                BlurredImage(
                    url = BASE_URL + question.correctAnswer.posterLink,
                    isBlurred = !answered,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(text = "♪", color = Color.White, fontSize = 72.sp, modifier = Modifier.align(Alignment.Center))
            }
            if (answered) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
                )
                TrackReveal(
                    title = question.correctAnswer.titleRu,
                    // A low poster has room for one of the two: news about the card matter more.
                    track =
                        "${question.correctAnswer.albumName} · ${question.correctAnswer.songName}"
                            .takeUnless { tinyPoster || (lowPoster && card != null) },
                    card = card.takeUnless { tinyPoster },
                    titleLines = if (lowPoster) 1 else 2,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
            if (loading) TrackLoading(modifier = Modifier.align(Alignment.Center))
            if (hints != null && !answered) hints(Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 6.dp, bottom = 6.dp))
            if (firstLetter != null && !answered) {
                FirstLetter(
                    letter = firstLetter,
                    big = maxHeight >= LETTER_POSTER_HEIGHT,
                    modifier = Modifier.align(Alignment.TopCenter).padding(bottom = HINTS_HEIGHT),
                    areaHeight = maxHeight - HINTS_HEIGHT,
                )
            }
            if (caption != null && !answered) {
                Text(
                    text = caption,
                    fontFamily = RussoOneFamily,
                    fontSize = 16.sp,
                    color = QuizColors.ink,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(QuizRadii.button))
                            .background(Color.White)
                            .border(QuizStrokes.panel, QuizColors.ink, RoundedCornerShape(QuizRadii.button))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            val verdict =
                when {
                    correct -> "ВЕРНО! +$lastPoints"
                    userAnswer == QuizAppViewModel.TIMED_OUT -> "ВРЕМЯ!"
                    else -> "МИМО!"
                }
            if (answered && !bigFeedback && !tinyPoster) {
                Text(
                    text = verdict,
                    fontFamily = RussoOneFamily,
                    fontSize = 16.sp,
                    color = QuizColors.ink,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .rotate(4f)
                            .clip(RoundedCornerShape(QuizRadii.card))
                            .background(Color.White)
                            .border(QuizStrokes.hero, color, RoundedCornerShape(QuizRadii.card))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            AnimatedVisibility(
                visible = answered && bigFeedback,
                enter =
                    if (reduceMotion) {
                        fadeIn(tween(120))
                    } else {
                        fadeIn(tween(150)) +
                            scaleIn(
                                initialScale = 0.5f,
                                animationSpec =
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                            )
                    },
                // Nothing to show on the way out once the next question is here.
                exit = if (answered) fadeOut(tween(120)) else ExitTransition.None,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.burst),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    ImpactText(
                        text = verdict,
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White,
                        tintColor = color,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondsLeft(
    timeRemaining: Long,
    critical: Boolean,
    pulse: Boolean,
) {
    // Swells at the start of every last second.
    val beat = if (critical && pulse && timeRemaining > 0L) (timeRemaining % 1000L) / 1000f else 0f
    Text(
        text = ((timeRemaining + 999L) / 1000L).toString(),
        fontFamily = RussoOneFamily,
        fontSize = 24.sp,
        color = if (critical) errorColor() else QuizColors.ink,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.widthIn(min = 36.dp).scale(1f + 0.25f * beat),
    )
}

@Composable
private fun HotStreak(count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$count подряд" },
    ) {
        Icon(
            imageVector = MangaIcons.Flame,
            contentDescription = null,
            tint = QuizColors.streakFire,
            modifier = Modifier.size(22.dp),
        )
        Text(text = "×$count", fontFamily = RussoOneFamily, fontSize = 16.sp, color = QuizColors.ink)
    }
}

@Composable
private fun TrackLoading(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 3.dp,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(text = "Загружаем трек…", color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun LivesIndicator(
    lives: Int,
    maxLives: Int,
) {
    val description = "Жизни: $lives из $maxLives"
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        repeat(maxLives) { i ->
            Icon(
                imageVector = if (i < lives) MangaIcons.Heart else MangaIcons.HeartEmpty,
                contentDescription = null,
                tint = if (i < lives) QuizColors.streakFire else QuizColors.inkMuted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun TrackReveal(
    title: String,
    track: String?,
    card: AnimeCard?,
    titleLines: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(12.dp)) {
        if (card != null && card.correctCount <= AnimeCard.GOAL) CardNews(card, Modifier.padding(bottom = 6.dp))
        Text(
            text = title,
            color = Color.White,
            fontFamily = RussoOneFamily,
            fontSize = 18.sp,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (track != null) {
            Text(
                text = track,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "Карточка 2 из 3": the right answer has just moved this anime's card forward. */
@Composable
private fun CardNews(
    card: AnimeCard,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(QuizRadii.pill)
    Row(
        modifier =
            modifier
                .clip(shape)
                .background(if (card.isOpen) QuizColors.gold else Color.White)
                .border(QuizStrokes.regular, QuizColors.ink, shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(MangaIcons.Cards, contentDescription = null, tint = QuizColors.ink, modifier = Modifier.size(18.dp))
        Text(
            text =
                when {
                    card.isOpen -> "Карточка открыта!"
                    card.correctCount == 1 -> "Новая карточка"
                    else -> "Карточка ${card.correctCount} из ${AnimeCard.GOAL}"
                },
            fontFamily = RussoOneFamily,
            fontSize = 14.sp,
            color = QuizColors.ink,
            maxLines = 1,
        )
    }
}

/** What the "Буква" hint gave. Big and on the poster: under the answers nobody would notice it. */
@Composable
private fun FirstLetter(
    letter: String,
    big: Boolean,
    areaHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalA11y.current.reduceMotion
    val pop = remember(letter) { Animatable(if (reduceMotion) 1f else 0.3f) }
    LaunchedEffect(letter) {
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    val shape = RoundedCornerShape(QuizRadii.button)
    Box(modifier = modifier.height(areaHeight), contentAlignment = Alignment.Center) {
        Column(
            modifier =
                Modifier
                    .scale(pop.value)
                    .clip(shape)
                    .background(Color.White)
                    .border(QuizStrokes.hero, QuizColors.hintPurple, shape)
                    .padding(horizontal = if (big) 22.dp else 12.dp, vertical = if (big) 8.dp else 4.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (big) "Начинается с" else "Начинается с «$letter»",
                fontFamily = RussoOneFamily,
                fontSize = 14.sp,
                color = QuizColors.ink,
                maxLines = 1,
            )
            if (big) {
                Text(text = letter, fontFamily = RussoOneFamily, fontSize = 60.sp, lineHeight = 64.sp, color = QuizColors.hintPurple)
            }
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(QuizRadii.button)
    val press = rememberMangaPressState()
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(shape)
                .background(Color.White)
                .border(QuizStrokes.regular, QuizColors.ink, shape)
                .mangaClickable(press, onClick = onClick)
                .mangaPressNudge(press),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MangaIcons.Close,
            contentDescription = "Закрыть",
            tint = QuizColors.ink,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun TimerBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(QuizRadii.pill)
    Box(
        modifier =
            modifier
                .height(20.dp)
                .clip(shape)
                .background(Color.White)
                .border(QuizStrokes.regular, QuizColors.ink, shape),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                    .height(20.dp)
                    .clip(shape)
                    .background(color),
        )
    }
}

@Composable
private fun ScoreChip(
    score: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(QuizRadii.pill)
    val content = QuizColors.on(tint)
    Row(
        modifier =
            modifier
                .clip(shape)
                .background(tint)
                .border(QuizStrokes.regular, QuizColors.ink, shape)
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Счёт: $score" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = MangaIcons.Star, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(text = score.toString(), fontFamily = RussoOneFamily, fontSize = 18.sp, color = content)
    }
}

@Composable
private fun OptionTile(
    text: String,
    minHeight: Dp,
    modifier: Modifier,
    highlight: Color?,
    iconGlyph: String?,
    enabled: Boolean,
    dimmed: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(QuizRadii.button)
    val press = rememberMangaPressState(enabled)
    val scale = bodyScale()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(end = QuizShadows.medium, bottom = QuizShadows.medium)
                .mangaPressShadow(
                    state = press,
                    restingShadow = QuizShadows.medium,
                    pressedShadow = 0.dp,
                    enabled = !dimmed,
                ).clip(shape)
                .background(
                    when {
                        dimmed -> QuizColors.paper2
                        highlight != null -> highlight.copy(alpha = 0.22f).compositeOver(Color.White)
                        else -> Color.White
                    },
                ).border(
                    width = if (highlight != null) QuizStrokes.hero else QuizStrokes.panel,
                    color = highlight ?: QuizColors.ink.copy(alpha = if (dimmed) 0.3f else 1f),
                    shape = shape,
                ).mangaClickable(press, enabled = enabled, onClick = onClick)
                .defaultMinSize(minHeight = minHeight)
                .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = QuizColors.ink.copy(alpha = if (dimmed) 0.5f else 1f),
            fontWeight = FontWeight.Medium,
            fontFamily = bodyFontFamily(),
            fontSize = (16f * scale).sp,
            lineHeight = (19f * scale).sp,
            // Two lines hold the longest titles; the cap keeps the tile height predictable.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // Always reserved, so the title doesn't reflow when the mark appears.
        Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (iconGlyph != null) {
                Text(
                    text = iconGlyph,
                    color = QuizColors.ink.copy(alpha = if (dimmed) 0.5f else 1f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        }
    }
}
