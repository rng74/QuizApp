package kz.yers.quiz.ui.composable.manga

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.yers.quiz.ui.theme.LocalModeTint
import kz.yers.quiz.ui.theme.QuizColors

/** Display text with the manga "triple-shadow" effect: ink behind tint behind the glyph itself. */
@Composable
fun ImpactText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    color: Color = QuizColors.ink,
    tintColor: Color? = null,
) {
    val tint = tintColor ?: LocalModeTint.current
    Box(modifier = modifier) {
        // Ink shadow — drawn first, deepest.
        Text(
            text = text,
            style = style,
            color = QuizColors.ink,
            modifier = Modifier.shadowCopy(2.5.dp),
        )
        // Tint shadow.
        Text(
            text = text,
            style = style,
            color = tint,
            modifier = Modifier.shadowCopy(1.25.dp),
        )
        // Front glyph.
        Text(
            text = text,
            style = style,
            color = color,
        )
    }
}

/** Shifted copy of the glyphs; screen readers must hear the text once, not three times. */
private fun Modifier.shadowCopy(shift: Dp) = this.offset(shift, shift).clearAndSetSemantics { }
