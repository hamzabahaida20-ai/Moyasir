package ma.juris.quiz

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** ما سبق طرحه لقانون واحد: حقائق وتواقيع صيغ الأسئلة. */
class QuizSnapshot(val facts: LinkedHashSet<String> = LinkedHashSet(), val sigs: LinkedHashSet<String> = LinkedHashSet())

/**
 * سجل ما سبق طرحه من أسئلة لكل قانون، لتجنب التكرار بين الاختبارات:
 *  - «حقيقة» (F): جملة قانونية بُني عليها سؤال؛
 *  - «توقيع» (S): صيغة سؤال بعينها (حقائقه + طريقة تعديل العبارات + الخيارات).
 * يُحفظ في ملف نصي لكل قانون داخل مجلد التطبيق الخاص، بحد أقصى [MAX] سطراً (الأقدم يُحذف أولاً).
 */
class QuizHistory(private val ctx: Context) {
    private companion object {
        const val MAX = 40_000
    }

    private fun file(lawId: String): File {
        val dir = File(ctx.filesDir, "quiz_history").also { it.mkdirs() }
        return File(dir, lawId.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".txt")
    }

    suspend fun load(lawId: String): QuizSnapshot = withContext(Dispatchers.IO) {
        val snap = QuizSnapshot()
        val f = file(lawId)
        if (f.exists()) {
            try {
                f.forEachLine { line ->
                    when {
                        line.startsWith("F|") -> snap.facts.add(line.substring(2))
                        line.startsWith("S|") -> snap.sigs.add(line.substring(2))
                    }
                }
            } catch (e: Exception) {
                // سجل تالف: نبدأ من جديد
            }
        }
        snap
    }

    suspend fun save(lawId: String, snap: QuizSnapshot) = withContext(Dispatchers.IO) {
        try {
            val facts = snap.facts.toList().takeLast(MAX / 2)
            val sigs = snap.sigs.toList().takeLast(MAX / 2)
            file(lawId).writeText(
                (facts.map { "F|$it" } + sigs.map { "S|$it" }).joinToString("\n"),
                Charsets.UTF_8,
            )
        } catch (e: Exception) {
            // الفشل في الحفظ لا يمنع الاختبار
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        File(ctx.filesDir, "quiz_history").listFiles()?.forEach { it.delete() }
    }
}
