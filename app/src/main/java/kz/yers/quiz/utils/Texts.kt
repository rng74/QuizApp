package kz.yers.quiz.utils

import java.time.Duration
import java.time.LocalDateTime

/** Russian plural: 1 день, 2 дня, 5 дней. */
fun plural(
    n: Int,
    one: String,
    few: String,
    many: String,
): String {
    val mod100 = n % 100
    return when {
        mod100 in 11..14 -> many
        n % 10 == 1 -> one
        n % 10 in 2..4 -> few
        else -> many
    }
}

fun daysText(n: Int): String = "$n ${plural(n, "день", "дня", "дней")}"

/** "16 ч 58 мин" until the daily changes, at local midnight. */
fun timeToNextDaily(now: LocalDateTime = LocalDateTime.now()): String {
    val minutes = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMinutes()
    val hours = minutes / 60
    return if (hours > 0) "$hours ч ${minutes % 60} мин" else "${minutes.coerceAtLeast(1)} мин"
}
