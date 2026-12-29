package kz.yers.quiz.ui.composable.cards

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import kz.yers.quiz.BASE_URL
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily

/** A collection card. The frame shows its rarity once it is open; a closed one has a lock. */
@Composable
fun CardTile(
    card: AnimeCard,
    modifier: Modifier = Modifier,
    titleSize: TextUnit = 12.sp,
    onClick: (() -> Unit)? = null,
) {
    MangaPanel(
        modifier = modifier,
        background = QuizColors.posterPlaceholder,
        borderColor = if (card.isOpen) card.rarity.tint else QuizColors.ink,
        borderWidth = if (card.isOpen) QuizStrokes.hero else QuizStrokes.regular,
        shadowOffset = QuizShadows.small,
        contentPadding = 0.dp,
        onClick = onClick,
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth().aspectRatio(CARD_RATIO).clearAndSetSemantics {
                    contentDescription = "${card.title}. ${cardStatus(card)}"
                },
        ) {
            CardPoster(card, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f)),
                ),
            )
            if (!card.isOpen) LockBadge(size = 28.dp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = card.title,
                    fontFamily = RussoOneFamily,
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.2f,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!card.isOpen) CardPips(card.correctCount, empty = Color.White.copy(alpha = 0.35f))
            }
        }
    }
}

private const val CARD_RATIO = 0.7f

fun cardStatus(card: AnimeCard): String =
    if (card.isOpen) "Открыта" else "Закрыта, узнано ${card.correctCount} из ${AnimeCard.GOAL}"

/** The poster of a card: the closer to opening, the clearer it gets. */
@Composable
fun CardPoster(
    card: AnimeCard,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val url = BASE_URL + card.posterLink
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hidden = if (card.isOpen) 0f else card.left.toFloat() / AnimeCard.GOAL
    // Modifier.blur does nothing before Android 12: a tiny decode, stretched, hides the poster there.
    val request =
        remember(url, hidden, canBlur) {
            ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .apply { if (hidden > 0f && !canBlur) size(Size((TINY_PX / hidden).toInt(), (TINY_PX / hidden).toInt())) }
                .build()
        }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.then(if (hidden > 0f && canBlur) Modifier.blur(MAX_BLUR * hidden) else Modifier),
    )
}

private val MAX_BLUR = 14.dp
private const val TINY_PX = 9f

@Composable
fun LockBadge(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White)
                .border(QuizStrokes.regular, QuizColors.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = MangaIcons.Lock, contentDescription = null, tint = QuizColors.ink, modifier = Modifier.size(size * 0.55f))
    }
}

/** One mark per right answer needed to open a card. */
@Composable
fun CardPips(
    count: Int,
    empty: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(AnimeCard.GOAL) { i ->
            Box(
                Modifier
                    .size(width = 18.dp, height = 7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (i < count) QuizColors.gold else empty),
            )
        }
    }
}
