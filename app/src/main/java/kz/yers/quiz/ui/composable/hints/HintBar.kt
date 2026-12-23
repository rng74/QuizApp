package kz.yers.quiz.ui.composable.hints

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.R
import kz.yers.quiz.model.HintType
import kz.yers.quiz.ui.composable.manga.mangaClickable
import kz.yers.quiz.ui.composable.manga.mangaPressShadow
import kz.yers.quiz.ui.composable.manga.rememberMangaPressState
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily

@Composable
fun HintBar(
    fiftyFiftyCount: Int,
    revealCount: Int,
    skipCount: Int,
    fiftyFiftyDisabled: Boolean,
    revealDisabled: Boolean,
    skipDisabled: Boolean,
    onUseHint: (HintType) -> Unit,
    onRequestAd: (HintType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HintCell(
            label = stringResource(R.string.hint_fifty_fifty),
            count = fiftyFiftyCount,
            disabled = fiftyFiftyDisabled,
            onUse = { onUseHint(HintType.FIFTY_FIFTY) },
            onRequestAd = { onRequestAd(HintType.FIFTY_FIFTY) },
            modifier = Modifier.weight(1f),
        )
        HintCell(
            label = stringResource(R.string.hint_reveal_letter),
            count = revealCount,
            disabled = revealDisabled,
            onUse = { onUseHint(HintType.REVEAL_LETTER) },
            onRequestAd = { onRequestAd(HintType.REVEAL_LETTER) },
            modifier = Modifier.weight(1f),
        )
        HintCell(
            label = stringResource(R.string.hint_skip),
            count = skipCount,
            disabled = skipDisabled,
            onUse = { onUseHint(HintType.SKIP) },
            onRequestAd = { onRequestAd(HintType.SKIP) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HintCell(
    label: String,
    count: Int,
    disabled: Boolean,
    onUse: () -> Unit,
    onRequestAd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = rememberMangaPressState(enabled = !disabled)
    val contentAlpha = if (disabled) 0.4f else 1f
    Box(
        modifier =
            modifier
                .padding(end = QuizShadows.small, bottom = QuizShadows.small)
                .mangaPressShadow(
                    state = press,
                    restingShadow = QuizShadows.small,
                    pressedShadow = 0.dp,
                    enabled = !disabled,
                ).clip(RoundedCornerShape(QuizRadii.button))
                .background(Color.White)
                .border(QuizStrokes.regular, QuizColors.ink.copy(alpha = contentAlpha), RoundedCornerShape(QuizRadii.button))
                .mangaClickable(press, enabled = !disabled) {
                    if (count > 0) onUse() else onRequestAd()
                }.defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontFamily = RussoOneFamily,
                fontSize = 13.sp,
                color = QuizColors.ink.copy(alpha = contentAlpha),
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (count > 0) stringResource(R.string.hint_count, count) else stringResource(R.string.hint_get_more),
                fontFamily = RussoOneFamily,
                fontSize = 11.sp,
                color = (if (count > 0) Color.White else QuizColors.ink).copy(alpha = contentAlpha),
                maxLines = 1,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(QuizRadii.pill))
                        .background((if (count > 0) QuizColors.ink else QuizColors.tintGlow).copy(alpha = contentAlpha))
                        .padding(horizontal = 8.dp, vertical = 1.dp),
            )
        }
    }
}
