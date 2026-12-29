package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.Rarity
import kz.yers.quiz.model.nearestFirst
import kz.yers.quiz.ui.composable.cards.CardPips
import kz.yers.quiz.ui.composable.cards.CardPoster
import kz.yers.quiz.ui.composable.cards.CardTile
import kz.yers.quiz.ui.composable.cards.LockBadge
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.plural

/** Every anime the player has recognised: first the cards about to open, then the open ones. */
@Composable
fun CollectionScreen(
    cards: List<AnimeCard>,
    titlesByRarity: Map<Rarity, Int>,
    onPlay: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<Rarity?>(null) }
    var openTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = remember(cards, filter) { cards.filter { filter == null || it.rarity == filter } }
    val closed = remember(shown) { shown.nearestFirst() }
    val open = remember(shown) { shown.filter { it.isOpen }.sortedByDescending { it.updatedAt } }

    cards.firstOrNull { it.title == openTitle }?.let { card ->
        CardDialog(card = card, onPlay = onPlay, onDismiss = { openTitle = null })
    }
    Column(modifier = Modifier.fillMaxSize().background(QuizColors.paper)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            wide("rule") {
                Text(
                    text = "Узнал аниме, и у тебя его карточка. Узнай его ${AnimeCard.GOAL} раза, и постер откроется.",
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    color = QuizColors.inkMuted,
                )
            }
            wide("filter") { RarityFilter(cards, titlesByRarity, selected = filter, onSelect = { filter = it }) }
            if (closed.isNotEmpty()) {
                wide("closed-title") { GridTitle("Ещё закрыты · ${closed.size}") }
                items(closed, key = { it.title }) { CardTile(it, onClick = { openTitle = it.title }) }
            }
            if (open.isNotEmpty()) {
                wide("open-title") { GridTitle("Открыты · ${open.size}") }
                items(open, key = { it.title }) { CardTile(it, onClick = { openTitle = it.title }) }
            }
            if (shown.isEmpty()) wide("empty") { EmptyCards(filter) }
            val total = filter?.let { titlesByRarity[it] } ?: titlesByRarity.values.sum()
            val left = total - shown.size
            if (shown.isNotEmpty() && left > 0) {
                wide("left") {
                    Text(
                        text = "Ещё не найдено: $left",
                        fontSize = 14.sp,
                        color = QuizColors.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }
            }
        }
        MangaButton(
            label = "Играть",
            onClick = onPlay,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, bottom = 12.dp),
            minHeight = 56.dp,
        )
    }
}

private fun LazyGridScope.wide(
    key: String,
    content: @Composable () -> Unit,
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun GridTitle(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = RussoOneFamily,
        fontSize = 14.sp,
        letterSpacing = 1.sp,
        color = QuizColors.ink,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** "Обычные 12 / 150": open cards against all titles of that rarity. */
@Composable
private fun RarityFilter(
    cards: List<AnimeCard>,
    titlesByRarity: Map<Rarity, Int>,
    selected: Rarity?,
    onSelect: (Rarity?) -> Unit,
) {
    val open = cards.filter { it.isOpen }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf<Rarity?>(null) + Rarity.entries).forEach { rarity ->
            val shape = RoundedCornerShape(QuizRadii.pill)
            val active = rarity == selected
            Row(
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                        .clip(shape)
                        .background(if (active) QuizColors.ink else Color.White)
                        .border(QuizStrokes.regular, QuizColors.ink, shape)
                        .selectable(selected = active, role = Role.Tab) { onSelect(rarity) }
                        .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (rarity != null) Box(Modifier.size(10.dp).clip(CircleShape).background(rarity.tint))
                val count = open.count { rarity == null || it.rarity == rarity }
                Text(
                    text = if (rarity == null) "Все · $count" else "${rarity.plural} $count / ${titlesByRarity[rarity] ?: 0}",
                    fontFamily = RussoOneFamily,
                    fontSize = 13.sp,
                    color = if (active) Color.White else QuizColors.ink,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EmptyCards(filter: Rarity?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(MangaIcons.Cards, contentDescription = null, tint = QuizColors.inkMuted, modifier = Modifier.size(48.dp))
        Text(
            text =
                when (filter) {
                    null -> "Узнай первое аниме, и его карточка появится здесь"
                    Rarity.COMMON -> "Обычные аниме чаще всего попадаются в режиме «Изи»"
                    Rarity.RARE -> "Редкие аниме попадаются в режиме «Норм» и в дневном вызове"
                    else -> "Такие аниме попадаются в режимах «Рандом» и «Шарю»"
                },
            fontSize = 15.sp,
            color = QuizColors.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )
    }
}

@Composable
private fun CardDialog(
    card: AnimeCard,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        MangaPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .widthIn(max = 200.dp)
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(QuizRadii.card))
                            .background(QuizColors.posterPlaceholder)
                            .border(QuizStrokes.hero, card.rarity.tint, RoundedCornerShape(QuizRadii.card)),
                    contentAlignment = Alignment.Center,
                ) {
                    CardPoster(card, Modifier.fillMaxSize())
                    if (!card.isOpen) LockBadge(size = 56.dp)
                }
                Text(
                    text = card.title,
                    fontFamily = RussoOneFamily,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    color = QuizColors.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${card.rarity.label} · ${card.titleOrig}",
                    fontSize = 13.sp,
                    color = QuizColors.inkMuted,
                    textAlign = TextAlign.Center,
                )
                if (card.isOpen) {
                    Text(
                        text = "Узнано ${card.correctCount} ${plural(card.correctCount, "раз", "раза", "раз")}",
                        fontSize = 15.sp,
                        color = QuizColors.ink,
                    )
                } else {
                    CardPips(card.correctCount, empty = QuizColors.ink.copy(alpha = 0.15f))
                    Text(
                        text = "Узнай ещё ${card.left} ${plural(card.left, "раз", "раза", "раз")}, и карточка откроется",
                        fontSize = 15.sp,
                        color = QuizColors.ink,
                        textAlign = TextAlign.Center,
                    )
                    MangaButton(label = "Играть", onClick = onPlay, modifier = Modifier.fillMaxWidth(), minHeight = 56.dp)
                }
                MangaButton(
                    label = "Закрыть",
                    variant = MangaButtonVariant.Ghost,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
