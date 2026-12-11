package ma.juris.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDs by preferencesDataStore(name = "settings")

class SettingsStore(private val ctx: Context) {

    data class Settings(
        // ---- المظهر ----
        /** 0 = حسب النظام، 1 = فاتح، 2 = ليلي */
        val themeMode: Int = 0,
        /** لوحة الألوان: 0 = نيلي مراكشي، 1 = زمردي، 2 = عنابي */
        val accent: Int = 3,
        // ---- القراءة ----
        val fontScale: Float = 1f,
        val lineSpacing: Float = 1.8f,
        /** نوع خط القراءة: "default" أو "serif" أو اسم ملف خط من assets/fonts */
        val readerFont: String = "default",
        /** القراءة الدافئة (تخفيف الأزرق): 0 = إيقاف، 1 = في الوضع الليلي فقط، 2 = دائماً */
        val warmMode: Int = 0,
        val warmStrength: Float = 0.5f,
        val keepScreenOn: Boolean = false,
        // ---- البحث ----
        /** 0 = كلمات وعبارات، 1 = رقم المادة */
        val searchMode: Int = 0,
        val historyEnabled: Boolean = true,
        val history: List<String> = emptyList(),
        // ---- متابعة القراءة ----
        val lastLawId: String = "",
        val lastOrdinal: Int = 0,
        // ---- التذكيرات ----
        val remindersEnabled: Boolean = false,
        /** أوقات التذكير بصيغة HH:mm */
        val reminderTimes: Set<String> = emptySet(),
        // ---- النصوص والتحديث ----
        val updateUrl: String = "",
        val autoUpdate: Boolean = false,
        /** الحزم المضمّنة التي استُوردت: اسم الملف|البصمة|معرّف القانون */
        val bundled: Set<String> = emptySet(),
        /** معرّفات قوانين حذفها المستخدم؛ لا تُعاد من الحزم المضمّنة تلقائياً */
        val deletedLaws: Set<String> = emptySet(),
        /** بصمة آخر فحص ناجح للحزم المضمّنة (وقت تحديث الـAPK + إصدار التطبيع): إن لم تتغير نتجاوز قراءة ملفات assets عند الإقلاع */
        val bundledStamp: String = "",
        /** إشعار عند صدور تحديث نصوص أو مستجد قانوني جديد */
        val notifyUpdates: Boolean = false,
        /** عدد أسئلة الاختبار */
        val quizCount: Int = 20,
        /** لقطات الأسئلة المحفوظة في المفضلة (JSON لكل سؤال)، لأن الأسئلة تُولَّد ديناميكياً */
        val favQuestions: Set<String> = emptySet(),
        /** نظام التنقيط: 0 = عادي (خطأ أو ترك = 0)، 1 = كندي (خطأ = -1) */
        val quizMode: Int = 0,
        /** قفل التطبيق بالبصمة أو رمز الهاتف */
        val appLock: Boolean = false,
        val sampleSeeded: Boolean = false,
    )

    private object K {
        val theme = intPreferencesKey("theme")
        val accent = intPreferencesKey("accent")
        val font = floatPreferencesKey("font_scale")
        val line = floatPreferencesKey("line_spacing")
        val serif = booleanPreferencesKey("serif_reader")
        val readerFont = stringPreferencesKey("reader_font")
        val warmMode = intPreferencesKey("warm_mode")
        val warmStrength = floatPreferencesKey("warm_strength")
        val notifyUpdates = booleanPreferencesKey("notify_updates")
        val quizCount = intPreferencesKey("quiz_count")
        val favQs = stringSetPreferencesKey("fav_questions")
        val quizMode = intPreferencesKey("quiz_mode")
        val appLock = booleanPreferencesKey("app_lock")
        val keepOn = booleanPreferencesKey("keep_screen_on")
        val searchMode = intPreferencesKey("search_mode")
        val historyOn = booleanPreferencesKey("history_on")
        val history = stringPreferencesKey("search_history")
        val lastLaw = stringPreferencesKey("last_law")
        val lastOrd = intPreferencesKey("last_ordinal")
        val remOn = booleanPreferencesKey("reminders_on")
        val times = stringSetPreferencesKey("reminder_times")
        val url = stringPreferencesKey("update_url")
        val autoUpdate = booleanPreferencesKey("auto_update")
        val bundled = stringSetPreferencesKey("bundled_packs")
        val deletedLaws = stringSetPreferencesKey("deleted_laws")
        val bundledStamp = stringPreferencesKey("bundled_stamp")
        val seeded = booleanPreferencesKey("sample_seeded")
    }

    private companion object {
        const val SEP = "\n"
        const val MAX_HISTORY = 8
    }

    val flow: Flow<Settings> = ctx.settingsDs.data.map { p ->
        Settings(
            themeMode = p[K.theme] ?: 0,
            accent = p[K.accent] ?: 3,
            fontScale = p[K.font] ?: 1f,
            lineSpacing = p[K.line] ?: 1.8f,
            // ترحيل الإعداد القديم (Serif) إلى الاختيار الجديد
            readerFont = p[K.readerFont] ?: if (p[K.serif] == true) "serif" else "default",
            warmMode = p[K.warmMode] ?: 0,
            warmStrength = p[K.warmStrength] ?: 0.5f,
            notifyUpdates = p[K.notifyUpdates] ?: false,
            quizCount = p[K.quizCount] ?: 20,
            favQuestions = p[K.favQs] ?: emptySet(),
            quizMode = p[K.quizMode] ?: 0,
            appLock = p[K.appLock] ?: false,
            keepScreenOn = p[K.keepOn] ?: false,
            searchMode = p[K.searchMode] ?: 0,
            historyEnabled = p[K.historyOn] ?: true,
            history = (p[K.history] ?: "").split(SEP).filter { it.isNotBlank() },
            lastLawId = p[K.lastLaw] ?: "",
            lastOrdinal = p[K.lastOrd] ?: 0,
            remindersEnabled = p[K.remOn] ?: false,
            reminderTimes = p[K.times] ?: emptySet(),
            updateUrl = p[K.url] ?: "",
            autoUpdate = p[K.autoUpdate] ?: false,
            bundled = p[K.bundled] ?: emptySet(),
            deletedLaws = p[K.deletedLaws] ?: emptySet(),
            bundledStamp = p[K.bundledStamp] ?: "",
            sampleSeeded = p[K.seeded] ?: false,
        )
    }

    suspend fun current(): Settings = flow.first()

    suspend fun setTheme(v: Int) { ctx.settingsDs.edit { it[K.theme] = v } }
    suspend fun setAccent(v: Int) { ctx.settingsDs.edit { it[K.accent] = v.coerceIn(0, 3) } }
    suspend fun setFontScale(v: Float) { ctx.settingsDs.edit { it[K.font] = v.coerceIn(0.8f, 1.8f) } }
    suspend fun setLineSpacing(v: Float) { ctx.settingsDs.edit { it[K.line] = v.coerceIn(1.4f, 2.4f) } }
    suspend fun setWarmMode(v: Int) { ctx.settingsDs.edit { it[K.warmMode] = v.coerceIn(0, 2) } }
    suspend fun setWarmStrength(v: Float) { ctx.settingsDs.edit { it[K.warmStrength] = v.coerceIn(0.1f, 1f) } }
    suspend fun addFavQuestion(json: String) { ctx.settingsDs.edit { it[K.favQs] = (it[K.favQs] ?: emptySet()) + json } }
    suspend fun removeFavQuestion(id: String) {
        ctx.settingsDs.edit { p ->
            val cur = p[K.favQs] ?: emptySet()
            p[K.favQs] = cur.filterNot { j -> try { org.json.JSONObject(j).optString("id") == id } catch (e: Exception) { false } }.toSet()
        }
    }
    suspend fun setQuizCount(v: Int) { ctx.settingsDs.edit { it[K.quizCount] = v.coerceIn(1, 200) } }
    suspend fun setQuizMode(v: Int) { ctx.settingsDs.edit { it[K.quizMode] = v.coerceIn(0, 1) } }
    suspend fun setNotifyUpdates(v: Boolean) { ctx.settingsDs.edit { it[K.notifyUpdates] = v } }
    suspend fun setAppLock(v: Boolean) { ctx.settingsDs.edit { it[K.appLock] = v } }
    suspend fun setReaderFont(v: String) { ctx.settingsDs.edit { it[K.readerFont] = v } }
    suspend fun setKeepScreenOn(v: Boolean) { ctx.settingsDs.edit { it[K.keepOn] = v } }
    suspend fun setSearchMode(v: Int) { ctx.settingsDs.edit { it[K.searchMode] = v.coerceIn(0, 1) } }
    suspend fun setHistoryEnabled(v: Boolean) {
        ctx.settingsDs.edit {
            it[K.historyOn] = v
            if (!v) it[K.history] = ""
        }
    }
    suspend fun setRemindersEnabled(v: Boolean) { ctx.settingsDs.edit { it[K.remOn] = v } }
    suspend fun setReminderTimes(v: Set<String>) { ctx.settingsDs.edit { it[K.times] = v } }
    suspend fun setUpdateUrl(v: String) { ctx.settingsDs.edit { it[K.url] = v.trim() } }
    suspend fun setAutoUpdate(v: Boolean) { ctx.settingsDs.edit { it[K.autoUpdate] = v } }
    suspend fun addDeletedLaw(id: String) { ctx.settingsDs.edit { it[K.deletedLaws] = (it[K.deletedLaws] ?: emptySet()) + id } }
    suspend fun removeDeletedLaw(id: String) { ctx.settingsDs.edit { it[K.deletedLaws] = (it[K.deletedLaws] ?: emptySet()) - id } }
    suspend fun setBundled(v: Set<String>) { ctx.settingsDs.edit { it[K.bundled] = v } }
    suspend fun setBundledStamp(v: String) { ctx.settingsDs.edit { it[K.bundledStamp] = v } }
    suspend fun setSampleSeeded(v: Boolean) { ctx.settingsDs.edit { it[K.seeded] = v } }

    suspend fun setLastRead(lawId: String, ordinal: Int) {
        ctx.settingsDs.edit {
            it[K.lastLaw] = lawId
            it[K.lastOrd] = ordinal
        }
    }

    suspend fun clearLastRead() {
        ctx.settingsDs.edit {
            it[K.lastLaw] = ""
            it[K.lastOrd] = 0
        }
    }

    /** يضيف عبارة بحث إلى أعلى السجل (دون تكرار، وبحد أقصى 8) إن كان السجل مفعّلاً. */
    suspend fun addHistory(query: String) {
        val q = query.trim().replace('\n', ' ')
        if (q.isEmpty()) return
        ctx.settingsDs.edit {
            if (it[K.historyOn] == false) return@edit
            val old = (it[K.history] ?: "").split(SEP).filter { s -> s.isNotBlank() }
            it[K.history] = (listOf(q) + old.filter { s -> s != q }).take(MAX_HISTORY).joinToString(SEP)
        }
    }

    suspend fun clearHistory() { ctx.settingsDs.edit { it[K.history] = "" } }
}
