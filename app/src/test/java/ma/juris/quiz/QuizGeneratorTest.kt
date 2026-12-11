package ma.juris.quiz

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizGeneratorTest {
    private val arts: List<SourceArticle> = (1..14).map { i ->
        SourceArticle(
            "$i",
            "يجوز للقاضي المكلف بالقضية أن يأمر بإجراء خبرة إضافية عند الاقتضاء رقم$i. " +
                "تختص محكمة الاستئناف بالنظر في الطعون المقدمة ضد الأحكام الابتدائية خلال أجل عشرة (10) أيام من التبليغ. " +
                "لا يقبل الطلب المقدم بعد انصرام الأجل المحدد قانونا من طرف المدين المعني بالأمر.",
        )
    }

    @Test fun generatesValidQuestionsFromLawText() {
        val gen = QuizGenerator("test-law", "قانون الاختبار", arts)
        assertTrue(gen.factCount > 0)
        val snap = QuizSnapshot()
        val test = gen.generate(5, snap, Random(1))
        assertTrue(test.questions.isNotEmpty())
        for (q in test.questions) {
            val ids = q.options.map { it.id }.toSet()
            assertTrue(q.text.isNotBlank())
            assertTrue(q.options.size in 3..4)
            assertTrue(ids.containsAll(q.correct))
            assertTrue(q.sources.isNotEmpty())
            assertTrue(q.options.map { it.text }.toSet().size == q.options.size)
        }
    }

    @Test fun historyIsUpdatedAndTestsDoNotRepeatTheSameQuestionTwice() {
        val gen = QuizGenerator("test-law", "قانون الاختبار", arts)
        val snap = QuizSnapshot()
        val a = gen.generate(4, snap, Random(2))
        val seenAfterFirst = snap.sigs.size
        val b = gen.generate(4, snap, Random(3))
        assertTrue(seenAfterFirst > 0)
        assertTrue(snap.sigs.size >= seenAfterFirst)
        val sigsA = a.questions.map { it.text + it.options.map { o -> o.text }.sorted() }.toSet()
        assertTrue(b.questions.none { (it.text + it.options.map { o -> o.text }.sorted()) in sigsA })
    }
}
