package ma.juris.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import ma.juris.JurisApp
import ma.juris.data.SettingsStore
import java.util.concurrent.TimeUnit

/** فحص دوري (كل 12 ساعة، عند توفر الإنترنت) لرابط التحديث، مع إشعار عند صدور جديد. */
object UpdateChecks {
    private const val WORK = "legal_update_check"

    fun sync(ctx: Context, s: SettingsStore.Settings) {
        val wm = WorkManager.getInstance(ctx)
        if (s.notifyUpdates && s.updateUrl.startsWith("https://")) {
            val req = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK)
        }
    }
}

class UpdateCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as JurisApp
        val s = app.settings.current()
        if (!s.notifyUpdates || !s.updateUrl.startsWith("https://")) return Result.success()
        return try {
            val before = app.legalDb.updates().observeAll().first().map { it.id }.toSet()
            val report = app.updater.run(s.updateUrl)
            val after = app.legalDb.updates().observeAll().first()
            val fresh = after.count { it.id !in before }
            val parts = ArrayList<String>()
            if (report.packsUpdated > 0) parts.add("تم تحديث ${report.packsUpdated} نص قانوني")
            if (fresh > 0) parts.add("$fresh مستجد قانوني جديد")
            if (parts.isNotEmpty()) Notifier.postUpdates(applicationContext, parts.joinToString(" و"))
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
