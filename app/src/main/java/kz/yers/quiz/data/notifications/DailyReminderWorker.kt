package kz.yers.quiz.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params
import kz.yers.quiz.data.local.dao.DailyAttemptDao
import kz.yers.quiz.data.prefs.UserPrefs
import kz.yers.quiz.model.nearestFirst
import kz.yers.quiz.repo.AnimeRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Once-a-day check (no server): if today's daily challenge is still unplayed, one notification.
 * [pickReminder] chooses what it is about.
 */
class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {
    private val dailyAttemptDao: DailyAttemptDao by inject()
    private val userPrefs: UserPrefs by inject()
    private val notifications: NotificationRepository by inject()
    private val analytics: Analytics by inject()
    private val repository: AnimeRepository by inject()

    override suspend fun doWork(): Result {
        val today = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
        val playedToday = dailyAttemptDao.forDay(today) != null
        if (playedToday) return Result.success()

        val streak = userPrefs.currentStreakDays.first()
        val lastPlayed = userPrefs.lastPlayedEpochDay.first()
        val streakAtRisk = streak > 0 && lastPlayed == today - 1

        val installedOn =
            Instant.ofEpochMilli(applicationContext.packageManager.getPackageInfo(applicationContext.packageName, 0).firstInstallTime)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toEpochDay()
        val reminder =
            pickReminder(
                today = today,
                lastActiveDay = maxOf(lastPlayed, installedOn),
                streakDays = streak,
                streakAtRisk = streakAtRisk,
                nearestCards = repository.cards().nearestFirst(),
            ) ?: return Result.success()
        val shown =
            notifications.notify(
                type = reminder.type,
                title = reminder.title,
                body = reminder.body,
                channel = NotificationChannels.REMINDERS,
            )
        // Only what really reached the tray: most devices without the permission never see it.
        if (shown) {
            analytics.log(
                Events.DAILY_REMINDER_SHOWN,
                Params.REMINDER_KIND to reminder.kind,
                Params.STREAK_AT_RISK to streakAtRisk,
                Params.STREAK_DAYS to streak,
            )
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily_reminder"
        private const val REMINDER_HOUR = 19

        /** Idempotent: enqueues a ~daily check, first fire at the next 19:00 local.
         *
         *  Time zone: both the epoch-day key (used by [DailyAttemptDao.forDay] and
         *  [AnimeRepository.getDailyQuestion]) and this reminder anchor follow
         *  [ZoneId.systemDefault]. A player who flies across time zones may see
         *  a same-day reminder shift, but the daily challenge resolves to a
         *  consistent track for "today" on the same device.
         */
        fun schedule(context: Context) {
            val zone = ZoneId.systemDefault()
            val now = LocalDateTime.now(zone)
            var next = now.with(LocalTime.of(REMINDER_HOUR, 0))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val initialDelayMinutes =
                java.time.Duration.between(now, next).toMinutes().coerceAtLeast(1)

            val request =
                PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
                    .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
