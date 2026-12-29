package kz.yers.quiz.ui.composable.hints

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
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

/**
 * The three hints. Each has its own colour, so that the row reads as buttons and not as more
 * answers; red and green are left out, they belong to the verdict.
 */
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
    minHeight: Dp = 52.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HintCell(
            label = stringResource(R.string.hint_fifty_fifty),
            count = fiftyFiftyCount,
            fill = QuizColors.accentBlue,
            disabled = fiftyFiftyDisabled,
            minHeight = minHeight,
            onUse = { onUseHint(HintType.FIFTY_FIFTY) },
            onRequestAd = { onRequestAd(HintType.FIFTY_FIFTY) },
            modifier = Modifier.weight(1f),
        )
        HintCell(
            label = stringResource(R.string.hint_reveal_letter),
            count = revealCount,
            fill = QuizColors.hintPurple,
            disabled = revealDisabled,
            minHeight = minHeight,
            onUse = { onUseHint(HintType.REVEAL_LETTER) },
            onRequestAd = { onRequestAd(HintType.REVEAL_LETTER) },
            modifier = Modifier.weight(1f),
        )
        HintCell(
            label = stringResource(R.string.hint_skip),
            count = skipCount,
            fill = QuizColors.tintGlow,
            disabled = skipDisabled,
            minHeight = minHeight,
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
    fill: Color,
    disabled: Boolean,
    minHeight: Dp,
    onUse: () -> Unit,
    onRequestAd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = rememberMangaPressState(enabled = !disabled)
    val shape = RoundedCornerShape(QuizRadii.button)
    // Opaque even when disabled: the row may lie on top of the poster.
    val surface = if (disabled) fill.copy(alpha = 0.35f).compositeOver(QuizColors.paper2) else fill
    val content = if (fill == QuizColors.tintGlow || disabled) QuizColors.ink else Color.White
    val contentAlpha = if (disabled) 0.5f else 1f
    Column(
        modifier =
            modifier
                .padding(end = QuizShadows.small, bottom = QuizShadows.small)
                .mangaPressShadow(
                    state = press,
                    restingShadow = QuizShadows.small,
                    pressedShadow = 0.dp,
                    enabled = !disabled,
                ).clip(shape)
                .background(surface)
                .border(QuizStrokes.panel, QuizColors.ink, shape)
                .mangaClickable(press, enabled = !disabled) {
                    if (count > 0) onUse() else onRequestAd()
                }.defaultMinSize(minHeight = minHeight)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            fontFamily = RussoOneFamily,
            fontSize = 14.sp,
            color = content.copy(alpha = contentAlpha),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (count > 0) stringResource(R.string.hint_count, count) else stringResource(R.string.hint_get_more),
            fontFamily = RussoOneFamily,
            fontSize = 11.sp,
            color = QuizColors.ink.copy(alpha = contentAlpha),
            maxLines = 1,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(QuizRadii.pill))
                    .background(Color.White.copy(alpha = contentAlpha))
                    .padding(horizontal = 8.dp, vertical = 1.dp),
        )
    }
}
