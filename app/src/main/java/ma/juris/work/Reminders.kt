package ma.juris.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ma.juris.JurisApp
import ma.juris.data.ReviewStatus
import ma.juris.data.SettingsStore
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** جدولة التذكيرات المحلية (لا تحتاج إنترنت) عبر WorkManager. */
object Reminders {
    private const val TAG_REMINDER = "review_reminder"
    private const val LEGACY_QUIZ_WORK = "quiz_due_check"

    private fun workName(time: String) = "reminder_" + time.replace(":", "")

    private fun delayUntil(time: String): Long {
        val parts = time.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 20
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }

    fun scheduleTime(ctx: Context, time: String) {
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntil(time), TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString("time", time).build())
            .addTag(TAG_REMINDER)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(workName(time), ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancelTime(ctx: Context, time: String) {
        WorkManager.getInstance(ctx).cancelUniqueWork(workName(time))
    }

    fun cancelAllReminders(ctx: Context) {
        WorkManager.getInstance(ctx).cancelAllWorkByTag(TAG_REMINDER)
    }

    /** يُستدعى عند فتح التطبيق وعند تغيير الإعدادات. */
    fun sync(ctx: Context, s: SettingsStore.Settings) {
        // تنظيف عمل قديم كان خاصاً بإشعار الاختبارات المؤجلة (حُذفت الميزة).
        WorkManager.getInstance(ctx).cancelUniqueWork(LEGACY_QUIZ_WORK)
        if (s.remindersEnabled) s.reminderTimes.forEach { scheduleTime(ctx, it) } else cancelAllReminders(ctx)
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as JurisApp
        val items = app.repo.reviewItemsNow()
        if (items.isNotEmpty()) {
            val needs = items.count { it.status != ReviewStatus.REVIEWED }
            Notifier.postReviewReminder(applicationContext, needs, items.size)
        }
        return Result.success()
    }
}
