package kz.yers.quiz.ui.composable.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes

/**
 * Manga-style surface — bordered card with an offset rectangle shadow (no Material elevation).
 *
 * With [onClick] the whole card is a button that presses into its shadow.
 */
@Composable
fun MangaPanel(
    modifier: Modifier = Modifier,
    background: Color = Color.White,
    shadowColor: Color = QuizColors.ink,
    shadowOffset: Dp = QuizShadows.large,
    borderColor: Color = QuizColors.ink,
    borderWidth: Dp = QuizStrokes.panel,
    cornerRadius: Dp = QuizRadii.card,
    contentPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val press = rememberMangaPressState(enabled = onClick != null)
    Box(
        modifier =
            modifier
                .padding(end = shadowOffset, bottom = shadowOffset)
                .mangaPressShadow(
                    state = press,
                    restingShadow = shadowOffset,
                    shadowColor = shadowColor,
                    cornerRadius = cornerRadius,
                    pressedShadow = 0.dp,
                )
                .clip(shape)
                .background(background)
                .border(borderWidth, borderColor, shape)
                .then(if (onClick != null) Modifier.mangaClickable(press, onClick = onClick) else Modifier)
                .padding(contentPadding),
    ) {
        content()
    }
}
