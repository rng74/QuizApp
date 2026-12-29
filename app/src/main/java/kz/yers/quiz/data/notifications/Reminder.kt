package kz.yers.quiz.data.notifications

import kz.yers.quiz.model.AnimeCard

/** The one evening notification. [kind] goes to analytics. */
data class Reminder(
    val type: NotificationType,
    val kind: String,
    val title: String,
    val body: String,
)

private val DAILY_TEXTS =
    listOf(
        "Дневной вызов ждёт 🎵" to "Пять треков, одна попытка. Угадаешь все?",
        "Сегодняшние пять треков 🎧" to "Все играют один и тот же набор. Проверь, на каком ты месте.",
        "Узнаешь с первых нот? 🎵" to "Дневной вызов меняется в полночь. Ещё можно успеть.",
    )

/**
 * What to remind of on [today], or null for silence. A streak about to break comes first. On two
 * days out of three it is a card that is almost open, otherwise the daily challenge. The longer the
 * player is away ([lastActiveDay]), the rarer it gets: a daily nag to someone who has left only
 * makes them turn notifications off.
 */
fun pickReminder(
    today: Long,
    lastActiveDay: Long,
    streakDays: Int,
    streakAtRisk: Boolean,
    nearestCards: List<AnimeCard>,
): Reminder? {
    val away = today - lastActiveDay
    val every =
        when {
            away <= 7 -> 1
            away <= 30 -> 3
            away <= 90 -> 7
            else -> return null
        }
    if (away % every != 0L) return null

    if (streakAtRisk) {
        return Reminder(
            type = NotificationType.STREAK_AT_RISK,
            kind = "streak",
            title = "Серия под угрозой! 🔥",
            body = "Сыграй дневной вызов сегодня, чтобы не потерять серию. Дней подряд: $streakDays.",
        )
    }
    // Another title every day, so that it doesn't read as the same message over and over.
    val candidates = nearestCards.filter { it.left == nearestCards.first().left }
    if (candidates.isNotEmpty() && today % 3 != 0L) {
        val card = candidates[(today % candidates.size).toInt()]
        val times = if (card.left == 1) "ещё один раз" else "ещё ${card.left} раза"
        return Reminder(
            type = NotificationType.CARD_ALMOST_OPEN,
            kind = "card",
            title = if (card.left == 1) "Осталось чуть-чуть! 🃏" else "Собери карточку 🃏",
            body = "Узнай «${card.title}» $times, и карточка откроется.",
        )
    }
    val (title, body) = DAILY_TEXTS[((today + today / 3) % DAILY_TEXTS.size).toInt()]
    return Reminder(NotificationType.DAILY_REMINDER, "daily", title, body)
}
