package ma.juris.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * يستورد تلقائياً كل ملفات الحزم JSON الموجودة داخل التطبيق في `assets/laws/` عند أول تشغيل،
 * فيجد المستخدم القوانين جاهزة دون رفع يدوي. يُعاد استيراد الملف فقط إذا تغيّر محتواه
 * (إصدار جديد من التطبيق) أو إذا فُقد قانونه من القاعدة. لا يمسّ المفضلة ولا بيانات المستخدم.
 * ملف تالف لا يوقف بقية الملفات.
 */
class BundledLaws(
    private val ctx: Context,
    private val importer: PackImporter,
    private val db: LegalDatabase,
    private val settings: SettingsStore,
    /** يحذف قانوناً (نصوصه فقط، لا بيانات المستخدم) */
    private val clear: suspend (String) -> Unit,
) {
    /** true إن تخطّى هذا التشغيل قراءة الملفات كلياً (لا تغيير منذ آخر فحص ناجح). */
    var fastPath = false
        private set

    /** تتغير مع كل تثبيت/تحديث للتطبيق، فتُفحص الحزم من جديد بعد أي إصدار جديد فقط. */
    private fun stamp(): String = try {
        "${ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime}|${ma.juris.core.ArabicText.NORM_VERSION}"
    } catch (e: Exception) {
        ""
    }

    private fun sha256(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** يرجع عدد الحزم التي استُوردت فعلاً في هذا التشغيل. */
    suspend fun run(): Int = withContext(Dispatchers.IO) {
        val files = (ctx.assets.list("laws") ?: emptyArray()).filter { it.endsWith(".json", ignoreCase = true) }.sorted()
        // كل عنصر مخزَّن بصيغة: اسم الملف|بصمة المحتوى|معرّف القانون
        val cur = settings.current()
        val deleted = cur.deletedLaws
        val known = cur.bundled.map { it.split('|') }.filter { it.size >= 3 }.associateBy { it[0] }
        val st = stamp()
        // مسار سريع: لا تغيير في الملفات ولا في القاعدة، فلا حاجة لقراءة 4.4 ميغابايت وحساب SHA-256 في كل تشغيل.
        if (st.isNotEmpty() && cur.bundledStamp == st && files.isNotEmpty() && known.keys == files.toSet()) {
            val laws = db.laws().getLaws().associateBy { it.id }
            if (known.values.all { it[2] in deleted || (laws[it[2]]?.articleCount ?: 0) > 0 }) {
                fastPath = true
                return@withContext 0
            }
        }
        // ملف حُذف من التطبيق في إصدار جديد (مثل القانون النموذجي): يُحذف قانونه من القاعدة أيضاً.
        val gone = known.filterKeys { it !in files }
        for ((_, parts) in gone) {
            try { clear(parts[2]) } catch (e: Exception) { }
        }
        if (files.isEmpty()) {
            settings.setBundled(emptySet())
            return@withContext 0
        }
        val entries = HashSet<String>()
        var imported = 0
        var failed = false
        for (f in files) {
            try {
                val bytes = ctx.assets.open("laws/$f").use { it.readBytes() }
                val hash = sha256(bytes + ma.juris.core.ArabicText.NORM_VERSION.toByte())
                val prev = known[f]
                // قانون حذفه المستخدم: لا يُعاد تلقائياً (يُستورد يدوياً إن أراده)
                if (prev != null && prev[2] in deleted) {
                    entries.add(prev.joinToString("|"))
                    continue
                }
                if (prev != null && prev[1] == hash && (db.laws().getLaw(prev[2])?.articleCount ?: 0) > 0) {
                    entries.add(prev.joinToString("|"))
                    continue
                }
                val r = importer.importJson(String(bytes, Charsets.UTF_8))
                entries.add("$f|$hash|${r.lawId}")
                imported++
            } catch (e: Exception) {
                // ملف غير صالح: نتجاهله ونُكمل
                failed = true
            }
        }
        settings.setBundled(entries)
        // لا تُحفظ البصمة إن فشل ملف: يُعاد الفحص الكامل في التشغيل التالي.
        if (!failed) settings.setBundledStamp(st)
        imported
    }
}
