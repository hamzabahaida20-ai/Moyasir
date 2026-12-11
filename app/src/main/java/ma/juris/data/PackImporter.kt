package ma.juris.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ma.juris.core.ArabicText
import ma.juris.core.ArticleCounter
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class PackException(message: String) : Exception(message)

/**
 * يستورد «حزمة قانون» JSON إلى القاعدة القانونية داخل معاملة واحدة: إما أن تنجح كاملة أو تبقى
 * النسخة المحلية السابقة كما هي. لا يمسّ بيانات المستخدم (المفضلة، المراجعة، الملاحظات، النتائج).
 *
 * صيغة الحزمة (schema = 1) موثّقة في README.md.
 */
class PackImporter(private val db: LegalDatabase) {

    class ImportResult(val lawId: String, val title: String, val articles: Int, val questions: Int)

    suspend fun importJson(json: String): ImportResult = withContext(Dispatchers.IO) {
        val parsed = try {
            parse(json)
        } catch (e: JSONException) {
            throw PackException("ملف الحزمة غير صالح: ${e.message}")
        }
        db.withTransaction {
            val existing = db.laws().getLaw(parsed.law.id)
            val law = parsed.law.copy(sortOrder = existing?.sortOrder ?: parsed.law.sortOrder)
            db.articles().deleteByLaw(law.id)
            db.questions().deleteByLaw(law.id)
            db.laws().upsertLaw(law)
            parsed.articles.chunked(500).forEach { db.articles().insertAll(it) }
            if (parsed.questions.isNotEmpty()) db.questions().insertAll(parsed.questions)
        }
        ImportResult(parsed.law.id, parsed.law.title, parsed.articles.size, parsed.questions.size)
    }

    /** يقرأ الحزمة دون كتابتها في القاعدة (لعرض ما سيتغير قبل التأكيد). */
    fun peek(json: String): ImportResult {
        val p = try {
            parse(json)
        } catch (e: JSONException) {
            throw PackException("ملف الحزمة غير صالح: ${e.message}")
        }
        return ImportResult(p.law.id, p.law.title, p.articles.size, p.questions.size)
    }

    private class Parsed(val law: LawEntity, val articles: List<ArticleEntity>, val questions: List<QuestionEntity>)

    private fun parse(json: String): Parsed {
        val root = JSONObject(json)
        if (root.optInt("schema", 0) != 1) throw PackException("إصدار صيغة الحزمة غير مدعوم (المطلوب schema = 1)")
        val lj = root.optJSONObject("law") ?: throw PackException("الحقل law مفقود")
        val id = lj.optString("id").trim()
        if (!Regex("[a-z0-9_-]{2,40}").matches(id)) {
            throw PackException("معرّف القانون (law.id) يجب أن يتكوّن من أحرف لاتينية صغيرة وأرقام وشرطات")
        }
        val title = lj.optString("title").trim()
        if (title.isEmpty()) throw PackException("عنوان القانون (law.title) مفقود")
        val arts = root.optJSONArray("articles") ?: throw PackException("الحقل articles مفقود")
        if (arts.length() == 0) throw PackException("لا توجد مواد داخل الحزمة")

        val label = lj.optString("articleLabel").trim().ifEmpty { "المادة" }
        val seen = HashMap<String, Int>()
        val articles = ArrayList<ArticleEntity>(arts.length())
        for (i in 0 until arts.length()) {
            val a = arts.getJSONObject(i)
            val num = a.optString("n").trim()
            val text = a.optString("text").trim()
            if (num.isEmpty() || text.isEmpty()) throw PackException("مادة غير مكتملة في الموضع ${i + 1}")
            var key = ArabicText.articleKey(num)
            if (key.isEmpty()) throw PackException("رقم مادة غير صالح في الموضع ${i + 1}: $num")
            val c = (seen[key] ?: 0) + 1
            seen[key] = c
            if (c > 1) key = "$key ($c)"
            articles.add(
                ArticleEntity(
                    lawId = id, ordinal = i, number = num, numberKey = key,
                    heading = a.optString("heading").trim(), text = text,
                    searchText = ArabicText.normalize(text),
                )
            )
        }

        val questions = ArrayList<QuestionEntity>()
        val qa = root.optJSONArray("questions")
        if (qa != null) {
            for (i in 0 until qa.length()) {
                val q = qa.getJSONObject(i)
                val opts = q.optJSONArray("options") ?: throw PackException("خيارات السؤال ${i + 1} مفقودة")
                val cor = q.optJSONArray("correct") ?: JSONArray()
                if (opts.length() < 2 || opts.length() > 8) throw PackException("عدد خيارات السؤال ${i + 1} يجب أن يكون بين 2 و8")
                for (j in 0 until cor.length()) {
                    if (cor.getInt(j) !in 0 until opts.length()) throw PackException("فهرس إجابة خارج النطاق في السؤال ${i + 1}")
                }
                val stem = q.optString("stem").trim()
                if (stem.isEmpty()) throw PackException("نص السؤال ${i + 1} مفقود")
                questions.add(
                    QuestionEntity(
                        id = "$id#" + q.optString("id", "q$i"),
                        lawId = id,
                        articleNumber = q.optString("article").trim(),
                        stem = stem,
                        optionsJson = opts.toString(),
                        correctJson = cor.toString(),
                        explanation = q.optString("explanation").trim(),
                    )
                )
            }
        }

        val law = LawEntity(
            id = id,
            title = title,
            shortName = lj.optString("shortName").trim().ifEmpty { title },
            articleLabel = label,
            sortOrder = lj.optInt("sortOrder", 100),
            officialNumber = lj.optString("officialNumber").trim(),
            issueDate = lj.optString("issueDate").trim(),
            publicationDate = lj.optString("publicationDate").trim(),
            effectiveDate = lj.optString("effectiveDate").trim(),
            amendments = lj.optString("amendments").trim(),
            source = lj.optString("source").trim(),
            sourceUrl = lj.optString("sourceUrl").trim(),
            lastVerified = lj.optString("lastVerified").trim(),
            version = lj.optString("version").trim(),
            isSample = lj.optBoolean("isSample", false),
            articleCount = ArticleCounter.count(articles.map { it.number }),
        )
        return Parsed(law, articles, questions)
    }
}
