package ma.juris.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * تحديث النصوص القانونية عبر الإنترنت من ملف manifest.json يحدده المستخدم (HTTPS فقط).
 * كل حزمة تُتحقق من بصمتها SHA-256 (إن وُجدت) وتُستورد داخل معاملة؛ فإذا فشلت تبقى النسخة المحلية السابقة.
 */
class Updater(private val importer: PackImporter, private val db: LegalDatabase) {

    class Report(val packsUpdated: Int, val packsUpToDate: Int, val updatesLoaded: Int, val errors: List<String>)

    suspend fun run(manifestUrl: String): Report = withContext(Dispatchers.IO) {
        val errors = ArrayList<String>()
        var updated = 0
        var upToDate = 0
        var updatesLoaded = 0

        val manifest = try {
            JSONObject(String(fetch(manifestUrl, 4 * 1024 * 1024), Charsets.UTF_8))
        } catch (e: Exception) {
            return@withContext Report(0, 0, 0, listOf("تعذّر قراءة ملف التحديث: ${e.message}"))
        }
        if (manifest.optInt("schema", 0) != 1) {
            return@withContext Report(0, 0, 0, listOf("صيغة ملف التحديث غير مدعومة"))
        }

        val packs = manifest.optJSONArray("packs")
        if (packs != null) {
            for (i in 0 until packs.length()) {
                val p = packs.optJSONObject(i) ?: continue
                val lawId = p.optString("lawId")
                val version = p.optString("version")
                val url = p.optString("url")
                try {
                    val local = db.laws().getLaw(lawId)
                    if (local != null && local.articleCount > 0 && version.isNotEmpty() && local.version == version) {
                        upToDate++
                        continue
                    }
                    val bytes = fetch(url, 64 * 1024 * 1024)
                    val expected = p.optString("sha256").lowercase()
                    if (expected.isNotEmpty() && sha256(bytes) != expected) {
                        throw IOException("بصمة الملف لا تطابق المتوقع")
                    }
                    importer.importJson(String(bytes, Charsets.UTF_8))
                    updated++
                } catch (e: Exception) {
                    errors.add("$lawId: ${e.message}")
                }
            }
        }

        val ups = manifest.optJSONArray("updates")
        if (ups != null) {
            val list = ArrayList<UpdateItemEntity>()
            for (i in 0 until ups.length()) {
                val u = ups.optJSONObject(i) ?: continue
                val title = u.optString("title").trim()
                if (title.isEmpty()) continue
                list.add(
                    UpdateItemEntity(
                        id = u.optString("id").ifEmpty { "u$i" },
                        lawId = u.optString("lawId"),
                        title = title,
                        summary = u.optString("summary").trim(),
                        status = u.optString("status").trim(),
                        sourceName = u.optString("sourceName").trim(),
                        sourceUrl = u.optString("sourceUrl").trim(),
                        date = u.optString("date").trim(),
                    )
                )
            }
            db.updates().clear()
            db.updates().insertAll(list)
            updatesLoaded = list.size
        }
        Report(updated, upToDate, updatesLoaded, errors)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fetch(url: String, maxBytes: Int): ByteArray {
        if (!url.startsWith("https://")) throw IOException("يُسمح بروابط HTTPS فقط")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        try {
            if (c.responseCode != 200) throw IOException("استجابة الخادم HTTP ${c.responseCode}")
            c.inputStream.use { ins ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16384)
                var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("حجم الملف أكبر من المسموح")
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            }
        } finally {
            c.disconnect()
        }
    }
}
