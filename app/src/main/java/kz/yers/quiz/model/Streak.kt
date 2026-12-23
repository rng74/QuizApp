package kz.yers.quiz.model

/** Streak length after playing on [today] (epoch day), given the stored [current] streak. */
fun nextStreak(
    current: Int,
    lastPlayedDay: Long,
    today: Long,
): Int =
    when (lastPlayedDay) {
        // today + 1: the local date moved back a day, e.g. after flying west past midnight.
        today, today + 1 -> current
        today - 1 -> current + 1
        else -> 1
    }

/** The stored streak is only rewritten when a run ends, so a broken one must be shown as 0. */
fun liveStreak(
    stored: Int,
    lastPlayedDay: Long,
    today: Long,
): Int = if (lastPlayedDay >= today - 1) stored else 0

/** Whether [day] belongs to the streak of [streakDays] days that ended on [lastPlayedDay]. */
fun isStreakDay(
    day: Long,
    streakDays: Int,
    lastPlayedDay: Long,
): Boolean = day <= lastPlayedDay && day > lastPlayedDay - streakDays
