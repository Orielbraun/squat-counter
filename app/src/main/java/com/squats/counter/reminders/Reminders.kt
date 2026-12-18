package com.squats.counter.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.squats.counter.MainActivity
import com.squats.counter.R
import com.squats.counter.data.AppDb
import com.squats.counter.data.Prefs
import com.squats.counter.data.Reminder
import com.squats.counter.data.Repo
import com.squats.counter.data.Rule
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Notifier {
    const val CHANNEL = "reminders"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "תזכורות אימון", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, id: Int, title: String, text: String) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1000 + id, notification)
        } catch (e: SecurityException) {
            // The permission was taken away: nothing to show.
        }
    }
}

object ReminderScheduler {
    private const val TAG = "reminder"

    fun scheduleAll(context: Context, reminders: List<Reminder>) {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)
        reminders.filter { it.enabled }.forEach { schedule(context, it, ExistingWorkPolicy.REPLACE) }
    }

    fun schedule(context: Context, r: Reminder, policy: ExistingWorkPolicy) {
        val next = nextTime(r, LocalDateTime.now()) ?: return
        val delay = Duration.between(LocalDateTime.now(), next).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("id" to r.id))
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("reminder_${r.id}", policy, request)
    }

    fun nextTime(r: Reminder, from: LocalDateTime): LocalDateTime? {
        for (i in 0..7) {
            val day = from.toLocalDate().plusDays(i.toLong())
            if (r.days.isNotEmpty() && day.dayOfWeek.value !in r.days) continue
            val at = day.atTime(r.hour, r.minute)
            if (at.isAfter(from.plusSeconds(30))) return at
        }
        return null
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val id = inputData.getInt("id", -1)
        val s = Prefs.get(ctx)
        val r = s.reminders.firstOrNull { it.id == id } ?: return Result.success()
        if (!r.enabled) return Result.success()

        val total = AppDb.get(ctx).dao().day(LocalDate.now().toString()).sumOf { it.reps }
        val message: Pair<String, String>? = when (r.rule) {
            Rule.NONE -> if (total == 0) "עוד לא עשית סקוואטים היום" to "גם סדרה אחת קצרה נחשבת. קום ותתחיל." else null
            Rule.BELOW_GOAL -> if (total < s.goal) {
                "נשארו ${s.goal - total} סקוואטים ליעד" to "עשית היום $total מתוך ${s.goal}."
            } else null
            Rule.BELOW_AMOUNT -> if (total < r.amount) {
                "עוד ${r.amount - total} סקוואטים" to "עשית היום $total. הצבת לעצמך לפחות ${r.amount} עד השעה הזאת."
            } else null
        }
        message?.let { (title, text) -> Notifier.show(ctx, r.id, title, text) }

        // The next time, after this one has finished.
        ReminderScheduler.schedule(ctx, r, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

/** Refreshes the widget once a day after midnight, so that it starts the new day at 0. */
class MidnightWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Repo.refresh(applicationContext)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay().plusSeconds(20)
            val request = PeriodicWorkRequestBuilder<MidnightWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, nextMidnight).toMillis(), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("midnight", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
