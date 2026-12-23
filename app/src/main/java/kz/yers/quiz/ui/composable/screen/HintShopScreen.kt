package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.HintInventory
import kz.yers.quiz.model.HintType
import kz.yers.quiz.ui.composable.hints.RewardedAdEffect
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.formatCoins
import kz.yers.quiz.utils.plural

private data class HintMeta(
    val type: HintType,
    val title: String,
    val desc: String,
    val icon: ImageVector,
)

private val HINTS =
    listOf(
        HintMeta(HintType.FIFTY_FIFTY, "50 / 50", "Убирает два неверных ответа", MangaIcons.Lightning),
        HintMeta(HintType.REVEAL_LETTER, "Буква", "Открывает первую букву ответа", MangaIcons.Star),
        HintMeta(HintType.SKIP, "Пропуск", "Пропускает трек без штрафа", MangaIcons.ChevronRight),
    )

@Composable
fun HintShopScreen(
    coins: Int,
    inventory: HintInventory,
    pendingAdType: HintType?,
    onBuyWithCoins: (HintType) -> Unit,
    onWatchAd: (HintType) -> Unit,
    onAdReward: () -> Unit,
    onAdDismiss: (unavailable: Boolean) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BalanceCard(coins)
        Text(
            text = "Монеты дают за верные ответы, дневной вызов и серию дней.",
            fontSize = 14.sp,
            color = QuizColors.inkMuted,
        )
        HINTS.forEach { meta ->
            HintCard(
                meta = meta,
                owned = inventory.countFor(meta.type),
                coins = coins,
                onBuyWithCoins = { onBuyWithCoins(meta.type) },
                onWatchAd = { onWatchAd(meta.type) },
            )
        }
    }

    RewardedAdEffect(
        active = pendingAdType != null,
        placement = "shop",
        onReward = onAdReward,
        onDismiss = onAdDismiss,
    )
}

@Composable
private fun BalanceCard(coins: Int) {
    OffsetBox(background = QuizColors.paper2) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(QuizColors.coinDeep)
                        .border(QuizStrokes.panel, QuizColors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MangaIcons.Coin,
                    contentDescription = null,
                    tint = QuizColors.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ТВОИ МОНЕТЫ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    color = QuizColors.inkMuted,
                )
                Text(
                    text = formatCoins(coins),
                    fontFamily = RussoOneFamily,
                    fontSize = 22.sp,
                    color = QuizColors.ink,
                )
            }
        }
    }
}

@Composable
private fun HintCard(
    meta: HintMeta,
    owned: Int,
    coins: Int,
    onBuyWithCoins: () -> Unit,
    onWatchAd: () -> Unit,
) {
    val price = meta.type.coinPrice
    val canAfford = coins >= price
    OffsetBox(background = Color.White) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = meta.icon,
                    contentDescription = null,
                    tint = QuizColors.ink,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.title.uppercase(),
                        fontFamily = RussoOneFamily,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp,
                        color = QuizColors.ink,
                    )
                    Text(
                        text = meta.desc,
                        fontSize = 13.sp,
                        color = QuizColors.inkMuted,
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(QuizRadii.pill))
                            .background(QuizColors.ink)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "есть: $owned",
                        fontFamily = RussoOneFamily,
                        fontSize = 13.sp,
                        color = Color.White,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MangaButton(
                    label = price.toString(),
                    enabled = canAfford,
                    leadingIcon = {
                        Icon(
                            imageVector = MangaIcons.Coin,
                            contentDescription = "Купить за монеты",
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    onClick = onBuyWithCoins,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                )
                MangaButton(
                    label = "▶ Бесплатно",
                    variant = MangaButtonVariant.Ghost,
                    onClick = onWatchAd,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                )
            }
            if (!canAfford) {
                Spacer(Modifier.height(6.dp))
                val missing = price - coins
                Text(
                    text = "Не хватает $missing ${plural(missing, "монеты", "монет", "монет")}",
                    fontSize = 13.sp,
                    color = QuizColors.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun OffsetBox(
    background: Color,
    content: @Composable () -> Unit,
) {
    MangaPanel(
        modifier = Modifier.fillMaxWidth(),
        background = background,
        shadowOffset = QuizShadows.medium,
        contentPadding = 0.dp,
        content = content,
    )
}
