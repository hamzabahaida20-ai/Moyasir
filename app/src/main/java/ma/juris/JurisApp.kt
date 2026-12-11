package ma.juris

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ma.juris.data.BundledLaws
import ma.juris.data.LegalDatabase
import ma.juris.data.PackImporter
import ma.juris.data.Repository
import ma.juris.data.SettingsStore
import ma.juris.data.Updater
import ma.juris.data.UserDatabase
import ma.juris.work.Notifier
import ma.juris.work.Reminders
import ma.juris.work.UpdateChecks

class JurisApp : Application() {
    lateinit var legalDb: LegalDatabase
    lateinit var userDb: UserDatabase
    lateinit var settings: SettingsStore
    lateinit var repo: Repository
    lateinit var importer: PackImporter
    lateinit var updater: Updater
    lateinit var quizHistory: ma.juris.quiz.QuizHistory
    /** حالة قفل التطبيق: تبقى في العملية فلا يُعاد القفل عند تدوير الشاشة. */
    var unlocked by mutableStateOf(false)
    var lastStopAt = 0L
    /** true أثناء استيراد القوانين المضمّنة عند أول تشغيل */
    var preparing by mutableStateOf(true)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // القاعدة القانونية قابلة لإعادة البناء من الحزم، أما قاعدة المستخدم فلا تُمسح أبداً.
        legalDb = Room.databaseBuilder(this, LegalDatabase::class.java, "legal.db")
            .fallbackToDestructiveMigration()
            .build()
        userDb = Room.databaseBuilder(this, UserDatabase::class.java, "user.db").build()
        settings = SettingsStore(this)
        repo = Repository(legalDb, userDb, settings)
        importer = PackImporter(legalDb)
        updater = Updater(importer, legalDb)
        quizHistory = ma.juris.quiz.QuizHistory(this)
        Notifier.createChannels(this)

        // تسخين قراءة الإعدادات بالتوازي مع فتح قاعدة البيانات، فتجهز الواجهة أسرع.
        appScope.launch { settings.current() }
        appScope.launch {
            repo.ensureSeed()
            // لا نصوص تجريبية: يُحذف ما بقي منها من نسخ قديمة.
            repo.purgeSamples()
            // القوانين المضمّنة داخل التطبيق (assets/laws): جاهزة دون رفع يدوي.
            val bundled = BundledLaws(this@JurisApp, importer, legalDb, settings) { repo.clearLaw(it) }
            try {
                bundled.run()
            } finally {
                preparing = false
            }
            // إعادة العدّ تقرأ أرقام كل المواد: لا لزوم لها حين لم يتغير شيء منذ آخر تشغيل.
            if (!bundled.fastPath) repo.recountLaws()
            // التذكيرات القديمة كانت مرتبطة بقائمة المراجعة المحذوفة.
            Reminders.cancelAllReminders(this@JurisApp)
            val cur = settings.current()
            UpdateChecks.sync(this@JurisApp, cur)
            // تحديث تلقائي اختياري: أي فشل (لا إنترنت…) يُتجاهل وتبقى النسخة المحلية.
            if (cur.autoUpdate && cur.updateUrl.startsWith("https://")) {
                try {
                    updater.run(cur.updateUrl)
                } catch (e: Exception) {
                }
            }
        }
    }
}
