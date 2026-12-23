package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kz.yers.quiz.ui.composable.manga.HalftoneOverlay
import kz.yers.quiz.ui.composable.manga.ImpactText
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

private data class OnboardingPage(
    val art: @Composable () -> Unit,
    val headline: String,
    val body: String,
)

private val pages =
    listOf(
        OnboardingPage(
            art = { OnboardingArtTap() },
            headline = "СЛУШАЙ.\nУГАДЫВАЙ.",
            body = "Играет трек из аниме. Выбери, откуда он: вариантов четыре.",
        ),
        OnboardingPage(
            art = { OnboardingArtBlur() },
            headline = "ПОСТЕР —\nПОДСКАЗКА.",
            body = "Пока играет музыка, постер размыт. Ответишь, и он станет чётким.",
        ),
        OnboardingPage(
            art = { OnboardingArtTimer() },
            headline = "БЫСТРЕЕ —\nОЧКОВ БОЛЬШЕ.",
            body = "На ответ 10 секунд. Жизней три: ошибка или вышедшее время отнимает одну.",
        ),
    )

@Composable
fun OnboardingScreen(
    onPlay: () -> Unit,
    onSkip: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.size - 1

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Пропустить",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = QuizColors.inkMuted,
            modifier =
                Modifier
                    .align(Alignment.End)
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            OnboardingPageContent(pages[page])
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            repeat(pages.size) { i ->
                val isActive = i == pagerState.currentPage
                Box(
                    modifier =
                        Modifier
                            .height(8.dp)
                            .width(if (isActive) 24.dp else 8.dp)
                            .clip(RoundedCornerShape(if (isActive) 4.dp else 8.dp))
                            .background(if (isActive) QuizColors.ink else QuizColors.ink.copy(alpha = 0.25f)),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        MangaButton(
            label = if (isLast) "ИГРАТЬ!" else "ДАЛЬШЕ",
            variant = MangaButtonVariant.Tint,
            onClick = {
                if (isLast) {
                    onPlay()
                } else {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            minHeight = 56.dp,
        )
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val artSize = minOf(240.dp, maxHeight * 0.42f)
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = maxHeight).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(end = QuizShadows.large, bottom = QuizShadows.large)
                        .size(artSize)
                        .drawBehind {
                            val o = QuizShadows.large.toPx()
                            val r = QuizRadii.button.toPx()
                            drawRoundRect(
                                color = QuizColors.ink,
                                topLeft = Offset(o, o),
                                size = Size(size.width, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                        .clip(RoundedCornerShape(QuizRadii.button))
                        .background(QuizColors.paper2)
                        .border(QuizStrokes.panel, QuizColors.ink, RoundedCornerShape(QuizRadii.button)),
            ) {
                page.art()
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = page.headline,
                fontFamily = RussoOneFamily,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                color = QuizColors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = page.body,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                color = QuizColors.ink.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
    }
}

@Composable
private fun OnboardingArtTap() {
    Box(modifier = Modifier.fillMaxSize()) {
        HalftoneOverlay(modifier = Modifier.fillMaxSize(), opacity = 0.45f)
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight(0.85f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(QuizColors.tint)
                        .border(QuizStrokes.hero, QuizColors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "▶",
                    fontSize = 56.sp,
                    color = QuizColors.ink,
                )
            }
        }
    }
}

/** The same drawn poster twice: as a few blurry blocks before the answer, sharp after it. */
@Composable
private fun OnboardingArtBlur() {
    Row(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf("?" to 5, "✓" to 60).forEach { (mark, cells) ->
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .aspectRatio(0.7f)
                        .clip(RoundedCornerShape(QuizRadii.card))
                        .drawBehind { drawSunsetPoster(cells) }
                        .border(QuizStrokes.panel, QuizColors.ink, RoundedCornerShape(QuizRadii.card)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mark,
                    fontFamily = RussoOneFamily,
                    fontSize = 28.sp,
                    color = QuizColors.ink,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(QuizStrokes.panel, QuizColors.ink, CircleShape)
                            .wrapContentSize(),
                )
            }
        }
    }
}

/** A sun over a mountain, sampled on a grid [cells] wide: few cells look pixelated. */
private fun DrawScope.drawSunsetPoster(cells: Int) {
    val cell = size.width / cells
    val rows = ceil(size.height / cell).toInt()
    for (row in 0 until rows) {
        for (col in 0 until cells) {
            val x = (col + 0.5f) / cells
            val y = (row + 0.5f) * cell / size.height
            val fromSun = hypot(x - 0.62f, (y - 0.32f) * size.height / size.width)
            val color =
                when {
                    y > 0.55f + abs(x - 0.4f) * 0.6f -> QuizColors.onboardingPosterTitle
                    fromSun < 0.2f -> QuizColors.tintGlow
                    else -> lerp(QuizColors.hintPurple, QuizColors.tint, y)
                }
            drawRect(color = color, topLeft = Offset(col * cell, row * cell), size = Size(cell + 1f, cell + 1f))
        }
    }
}

@Composable
private fun OnboardingArtTimer() {
    Box(modifier = Modifier.fillMaxSize()) {
        HalftoneOverlay(modifier = Modifier.fillMaxSize(), opacity = 0.4f)
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight(0.9f)
                        .aspectRatio(1f)
                        .drawBehind {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawCircle(
                                color = Color.White,
                                radius = size.minDimension / 2f - QuizStrokes.hero.toPx() / 2f,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                color = QuizColors.ink,
                                radius = size.minDimension / 2f - QuizStrokes.hero.toPx() / 2f,
                                center = Offset(cx, cy),
                                style = Stroke(width = QuizStrokes.hero.toPx()),
                            )
                        },
                contentAlignment = Alignment.Center,
            ) {
                ImpactText(
                    text = "10",
                    style =
                        androidx.compose.material3.MaterialTheme.typography.displayLarge.copy(
                            fontSize = 56.sp,
                        ),
                    tintColor = QuizColors.streakFire,
                )
            }
        }
    }
}
