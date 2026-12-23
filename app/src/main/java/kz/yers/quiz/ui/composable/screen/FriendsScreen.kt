package kz.yers.quiz.ui.composable.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.AddFriendResult
import kz.yers.quiz.model.FriendCard
import kz.yers.quiz.ui.composable.manga.MangaButton
import kz.yers.quiz.ui.composable.manga.MangaButtonVariant
import kz.yers.quiz.ui.composable.manga.MangaDialog
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.MangaPanel
import kz.yers.quiz.ui.composable.manga.SpeechBubble
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizShadows
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.friendInviteText
import kz.yers.quiz.utils.shareText

@Composable
fun FriendsScreen(
    myCode: String?,
    friends: List<FriendCard>,
    loading: Boolean,
    myBestScore: Int,
    addStatus: AddFriendResult?,
    onAddFriend: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onClearStatus: () -> Unit,
    onCodeShared: () -> Unit = {},
) {
    var input by remember { mutableStateOf("") }
    LaunchedEffect(addStatus) {
        if (addStatus == AddFriendResult.Ok) input = ""
    }
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(QuizColors.paper)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { MyCodeCard(myCode, onCodeShared) }
        item {
            AddFriendCard(
                input = input,
                onInputChange = {
                    input = it
                    if (addStatus != null) onClearStatus()
                },
                onAdd = { onAddFriend(friendCodeFrom(input)) },
                status = addStatus,
            )
        }
        item {
            Text(
                text = "ТВОИ ДРУЗЬЯ · ${friends.size}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp,
                color = QuizColors.inkMuted,
            )
        }
        if (friends.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    SpeechBubble(
                        text =
                            if (loading) {
                                "Загружаем…"
                            } else {
                                "Пока никого.\nДобавь друга по коду выше!"
                            },
                    )
                }
            }
        } else {
            items(friends, key = { it.uid }) { friend ->
                FriendRow(
                    friend = friend,
                    myBestScore = myBestScore,
                    onRemove = { onRemoveFriend(friend.uid) },
                )
            }
        }
    }
}

@Composable
private fun MyCodeCard(
    myCode: String?,
    onCodeShared: () -> Unit,
) {
    val context = LocalContext.current
    OffsetCard(background = QuizColors.paper2) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "ТВОЙ КОД",
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = QuizColors.inkMuted,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = myCode ?: "недоступен — нужен интернет",
                fontFamily = RussoOneFamily,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                color = QuizColors.ink,
            )
            Spacer(Modifier.height(12.dp))
            val clipboard = LocalClipboardManager.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MangaButton(
                    label = "Отправить",
                    enabled = myCode != null,
                    onClick = {
                        myCode?.let { code ->
                            shareText(
                                context = context,
                                text = friendInviteText(code),
                                chooserTitle = "Отправить код",
                            )
                            onCodeShared()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                var copied by remember { mutableStateOf(false) }
                MangaButton(
                    label = if (copied) "Готово ✓" else "Копировать",
                    variant = MangaButtonVariant.Ghost,
                    enabled = myCode != null,
                    onClick = {
                        myCode?.let {
                            clipboard.setText(AnnotatedString(it))
                            copied = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AddFriendCard(
    input: String,
    onInputChange: (String) -> Unit,
    onAdd: () -> Unit,
    status: AddFriendResult?,
) {
    OffsetCard(background = Color.White) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "ДОБАВИТЬ ДРУГА",
                fontFamily = RussoOneFamily,
                fontSize = 16.sp,
                letterSpacing = 1.sp,
                color = QuizColors.ink,
            )
            Spacer(Modifier.height(10.dp))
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
                    onValueChange = { onInputChange(it.trim()) },
                    singleLine = true,
                    cursorBrush = SolidColor(QuizColors.ink),
                    textStyle =
                        TextStyle(color = QuizColors.ink, fontFamily = RussoOneFamily, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (input.isEmpty()) {
                            Text(
                                text = "Вставь код друга",
                                fontSize = 14.sp,
                                color = QuizColors.inkMuted,
                            )
                        }
                        inner()
                    },
                )
            }
            status?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text =
                        when (it) {
                            AddFriendResult.Ok -> "Друг добавлен ✓"
                            AddFriendResult.NotFound -> "Игрок не найден. Проверь код."
                            AddFriendResult.Self -> "Это твой собственный код"
                            AddFriendResult.Offline -> "Нет соединения. Попробуй позже."
                        },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (it == AddFriendResult.Ok) QuizColors.modeEasy else QuizColors.modeShit,
                )
            }
            Spacer(Modifier.height(12.dp))
            val clipboard = LocalClipboardManager.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MangaButton(
                    label = "Вставить",
                    variant = MangaButtonVariant.Ghost,
                    onClick = { clipboard.getText()?.let { onInputChange(friendCodeFrom(it.text)) } },
                    modifier = Modifier.weight(1f),
                )
                MangaButton(
                    label = "Добавить",
                    enabled = input.isNotBlank(),
                    onClick = onAdd,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: FriendCard,
    myBestScore: Int,
    onRemove: () -> Unit,
) {
    var askRemove by remember { mutableStateOf(false) }
    if (askRemove) {
        MangaDialog(
            title = "Удалить из друзей?",
            body = "${friend.name} пропадёт из списка. Вернуть можно только по коду.",
            onDismiss = { askRemove = false },
        ) {
            MangaButton(label = "Оставить", onClick = { askRemove = false }, modifier = Modifier.fillMaxWidth())
            MangaButton(
                label = "Удалить",
                variant = MangaButtonVariant.Ghost,
                onClick = {
                    askRemove = false
                    onRemove()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    OffsetCard(background = Color.White) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(QuizColors.tintGlow)
                        .border(QuizStrokes.regular, QuizColors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = friend.name.take(1).uppercase(),
                    fontFamily = RussoOneFamily,
                    fontSize = 18.sp,
                    color = QuizColors.ink,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.name,
                    fontFamily = RussoOneFamily,
                    fontSize = 15.sp,
                    color = QuizColors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = comparisonLabel(friend.bestScore, myBestScore),
                    fontSize = 13.sp,
                    color = QuizColors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = { askRemove = true }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    // Back glyph was semantically wrong for "remove"; Close (×) reads as delete.
                    imageVector = MangaIcons.Close,
                    contentDescription = "Удалить друга",
                    tint = QuizColors.ink,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun comparisonLabel(
    friendScore: Int?,
    myBestScore: Int,
): String {
    if (friendScore == null) return "Рекорд скрыт"
    val diff = friendScore - myBestScore
    return when {
        diff > 0 -> "Рекорд $friendScore · впереди тебя на $diff"
        diff < 0 -> "Рекорд $friendScore · ты впереди на ${-diff}"
        else -> "Рекорд $friendScore · ничья"
    }
}

@Composable
private fun OffsetCard(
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

/** The code out of whatever was copied: the code itself or the whole invitation around it. */
internal fun friendCodeFrom(text: String): String =
    text.split(Regex("\\s+")).firstOrNull { CODE.matches(it) }
        ?: text.filter { it.isLetterOrDigit() }.take(MAX_CODE_LENGTH)

private const val MAX_CODE_LENGTH = 64
private val CODE = Regex("[A-Za-z0-9]{20,}")
