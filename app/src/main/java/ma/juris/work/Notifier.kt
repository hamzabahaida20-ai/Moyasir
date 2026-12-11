package ma.juris.work

import android.Manifest
import android.annotation.SuppressLint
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
import ma.juris.MainActivity
import ma.juris.R

object Notifier {
    const val CH_REVIEW = "review_reminders"
    const val CH_UPDATES = "legal_updates"
    private const val ID_UPDATES = 1003
    private const val LEGACY_CH_QUIZ = "quiz_due"
    private const val ID_REVIEW = 1001

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_REVIEW, "تذكيرات المراجعة", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_UPDATES, "تحديثات القوانين والمستجدات", NotificationManager.IMPORTANCE_DEFAULT)
        )
        // قناة قديمة كانت للاختبارات (حُذفت ميزة الاختبارات).
        nm.deleteNotificationChannel(LEGACY_CH_QUIZ)
    }

    fun hasPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun open(ctx: Context, route: String): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", route)
        }
        return PendingIntent.getActivity(ctx, route.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, channel: String, id: Int, title: String, text: String, route: String) {
        if (!hasPermission(ctx) || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open(ctx, route))
            .build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }

    fun postUpdates(ctx: Context, text: String) {
        post(ctx, CH_UPDATES, ID_UPDATES, "تحديث قانوني جديد", text, "updates")
    }

    fun postReviewReminder(ctx: Context, needsReview: Int, total: Int) {
        val text = if (needsReview > 0) "لديك $needsReview مادة بانتظار المراجعة في قائمتك."
        else "راجع المواد المحفوظة في قائمتك (عددها $total) لتثبيت حفظها."
        post(ctx, CH_REVIEW, ID_REVIEW, "حان وقت المراجعة", text, "library")
    }
}
