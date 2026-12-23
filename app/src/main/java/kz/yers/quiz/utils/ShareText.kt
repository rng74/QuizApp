package kz.yers.quiz.utils

import android.content.Context
import android.content.Intent
import kz.yers.quiz.model.AnswerMark

private const val ROW = 5
private const val WIDE_ROW = 10
private const val PLAY_URL = "https://play.google.com/store/apps/details?id=kz.yers.quiz"

/** Where a shared link came from; ends up as utm_campaign in the install report. */
enum class ShareSource(val campaign: String) {
    RESULT("result"),
    DAILY("daily"),
    DUEL("duel"),
    FRIEND("friend"),
}

/** Store link carrying a Play install referrer, so installs from shares can be told apart. */
fun storeLink(source: ShareSource): String =
    "$PLAY_URL&referrer=utm_source%3Dapp%26utm_medium%3Dshare%26utm_campaign%3D${source.campaign}"

/**
 * Spoiler-safe Wordle-style grid: one square per question, in play order. Never leaks track
 * titles, so it's safe to paste anywhere.
 */
fun emojiGridFor(marks: List<AnswerMark>): String =
    marks
        .chunked(if (marks.size > 2 * ROW) WIDE_ROW else ROW)
        .joinToString("\n") { row ->
            row.joinToString("") {
                when (it) {
                    AnswerMark.CORRECT -> "🟩"
                    AnswerMark.WRONG -> "🟥"
                    AnswerMark.SKIPPED -> "⬜"
                }
            }
        }

/** The full "побей мой результат" challenge message: header + grid + score + store link. */
fun buildScoreShareText(
    score: Int,
    marks: List<AnswerMark>,
    isDaily: Boolean,
    modeName: String?,
): String {
    val header =
        when {
            isDaily -> "АНИМЕ КВИЗ · Дневной вызов"
            modeName != null -> "АНИМЕ КВИЗ · ${modeName.uppercase()}"
            else -> "АНИМЕ КВИЗ"
        }
    return buildString {
        appendLine(header)
        if (marks.isNotEmpty()) appendLine(emojiGridFor(marks))
        appendLine("Счёт: $score")
        appendLine("Побей мой результат 👇")
        append(storeLink(if (isDaily) ShareSource.DAILY else ShareSource.RESULT))
    }
}

fun duelInviteText(code: String): String =
    "Сыграй со мной в АНИМЕ КВИЗ! Код дуэли: $code\n" +
        "Введи его на вкладке «Дуэль».\n" +
        storeLink(ShareSource.DUEL)

fun friendInviteText(code: String): String =
    "Добавь меня в Аниме Квиз! Мой код друга:\n$code\n" +
        "Введи его в «Профиль» → «Друзья».\n" +
        storeLink(ShareSource.FRIEND)

fun shareText(
    context: Context,
    text: String,
    chooserTitle: String,
) {
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    val chooser =
        Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    context.startActivity(chooser)
}
