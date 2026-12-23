package kz.yers.quiz.ui.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kz.yers.quiz.model.DEFAULT_PLAYER_NAME
import kz.yers.quiz.model.MAX_PLAYER_NAME_LENGTH
import kz.yers.quiz.model.cleanPlayerName
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.ui.theme.bodyFontFamily
import kz.yers.quiz.ui.theme.bodyScale

/** Asks for the name shown on the leaderboards, in duels and to friends. */
@Composable
fun PlayerNameDialog(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by rememberSaveable {
        mutableStateOf(if (currentName == DEFAULT_PLAYER_NAME) "" else currentName)
    }
    val valid = cleanPlayerName(input) != null
    val save = { if (valid) onSave(input) }
    Dialog(onDismissRequest = onDismiss) {
        MangaPanel(
            modifier = Modifier.fillMaxWidth(),
            shadowOffset = QuizShadows.medium,
            contentPadding = 18.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Как тебя зовут?",
                    fontFamily = RussoOneFamily,
                    fontSize = 18.sp,
                    letterSpacing = 1.sp,
                    color = QuizColors.ink,
                )
                val scale = bodyScale()
                Text(
                    text = "Имя увидят другие игроки в рейтинге и дуэлях. Лучше взять псевдоним.",
                    fontFamily = bodyFontFamily(),
                    fontSize = (14f * scale).sp,
                    lineHeight = (19f * scale).sp,
                    color = QuizColors.ink.copy(alpha = 0.8f),
                )
                val shape = RoundedCornerShape(QuizRadii.button)
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(QuizColors.paper)
                            .border(QuizStrokes.panel, QuizColors.ink, shape)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { if (it.length <= MAX_PLAYER_NAME_LENGTH) input = it },
                        singleLine = true,
                        cursorBrush = SolidColor(QuizColors.ink),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done,
                            ),
                        keyboardActions = KeyboardActions(onDone = { save() }),
                        textStyle =
                            TextStyle(color = QuizColors.ink, fontFamily = RussoOneFamily, fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (input.isEmpty()) {
                                Text(
                                    text = "Твой ник",
                                    fontSize = 16.sp,
                                    color = QuizColors.inkMuted,
                                )
                            }
                            inner()
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MangaButton(
                        label = "НЕ СЕЙЧАС",
                        variant = MangaButtonVariant.Ghost,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    MangaButton(
                        label = "СОХРАНИТЬ",
                        variant = MangaButtonVariant.Tint,
                        enabled = valid,
                        onClick = save,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
