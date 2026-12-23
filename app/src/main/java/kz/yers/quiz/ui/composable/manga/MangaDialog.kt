package kz.yers.quiz.ui.composable.manga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.ui.theme.bodyFontFamily
import kz.yers.quiz.ui.theme.bodyScale

/** The app's one dialog: a manga panel with a title, a message and full-width [actions] below. */
@Composable
fun MangaDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    closeOnTapOutside: Boolean = true,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = closeOnTapOutside),
    ) {
        MangaPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val scale = bodyScale()
                Text(text = title, fontFamily = RussoOneFamily, fontSize = 20.sp, color = QuizColors.ink)
                Text(
                    text = body,
                    fontFamily = bodyFontFamily(),
                    fontSize = (15f * scale).sp,
                    color = QuizColors.ink.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(4.dp))
                actions()
            }
        }
    }
}
