package ma.juris.data

import org.json.JSONArray
import org.json.JSONObject

class QuizOption(val id: String, val text: String)

/**
 * سؤال اختيار من متعدد. [correct] قد تحوي خياراً واحداً أو أكثر أو كل الخيارات، وإن كانت فارغة فالجواب «جميع الأجوبة خاطئة».
 * [multi] يحدد واجهة الإجابة: true = اختيار متعدد (دون كشف عدد الإجابات الصحيحة)، false = اختيار واحد.
 * [sources] أرقام المواد التي بُني عليها السؤال داخل القانون نفسه.
 */
class QuizQuestion(
    val id: String,
    val lawId: String,
    val text: String,
    val options: List<QuizOption>,
    val correct: Set<String>,
    val explanation: String,
    val sources: List<String>,
    val group: String = id,
    val multi: Boolean = correct.size > 1,
)

/** تحويل السؤال إلى JSON وبالعكس: لحفظ لقطة من السؤال في المفضلة (الأسئلة تُولَّد ديناميكياً ولا يمكن إعادة توليد السؤال نفسه). */
object QuizSerializer {
    fun toJson(q: QuizQuestion): String = JSONObject().apply {
        put("id", q.id)
        put("lawId", q.lawId)
        put("text", q.text)
        put("explanation", q.explanation)
        put("multi", q.multi)
        put("options", JSONArray().apply { q.options.forEach { put(JSONObject().put("id", it.id).put("text", it.text)) } })
        put("correct", JSONArray().apply { q.correct.forEach { put(it) } })
        put("sources", JSONArray().apply { q.sources.forEach { put(it) } })
    }.toString()

    fun fromJson(s: String): QuizQuestion? = try {
        val o = JSONObject(s)
        val oa = o.getJSONArray("options")
        val opts = (0 until oa.length()).map { val x = oa.getJSONObject(it); QuizOption(x.getString("id"), x.getString("text")) }
        val ca = o.getJSONArray("correct")
        val sa = o.getJSONArray("sources")
        QuizQuestion(
            id = o.getString("id"),
            lawId = o.getString("lawId"),
            text = o.getString("text"),
            options = opts,
            correct = (0 until ca.length()).map { ca.getString(it) }.toSet(),
            explanation = o.optString("explanation"),
            sources = (0 until sa.length()).map { sa.getString(it) },
            multi = o.optBoolean("multi", false),
        )
    } catch (e: Exception) {
        null
    }
}
