package ma.juris.quiz

import ma.juris.data.QuizOption
import ma.juris.data.QuizQuestion
import kotlin.math.abs
import kotlin.random.Random

class SourceArticle(val number: String, val text: String)

class GeneratedTest(val questions: List<QuizQuestion>, val historyReset: Boolean)

/**
 * مولّد أسئلة ديناميكي يعمل على الجهاز وحده انطلاقاً من نصوص مواد القانون (ملف JSON المضمّن):
 *  1) يستخرج «حقائق»: جملاً قانونية مستقلة من نصوص المواد (دون الاعتماد على ترتيب المواد).
 *  2) يبني منها أسئلة بثلاث صيغ:
 *     - عبارات صحيحة/خاطئة متعددة الإجابات: 4 عبارات منها صحيح 0..4 (واحدة أو اثنتان أو أكثر أو كلها أو لا شيء)،
 *       والخاطئة تُصنع بتعديل الجملة الأصلية (قلب الحكم، تغيير مدة، تبديل جهة، قلب ظرف) مع التأكد أنها لا ترد حرفياً في القانون؛
 *     - إكمال مدة/أجل (أعداد) بإجابة واحدة أو «جميع الأجوبة خاطئة»؛
 *     - إكمال الجهة المختصة بإجابة واحدة أو «جميع الأجوبة خاطئة».
 *  3) يتتبع ما سبق طرحه (QuizHistory) ويتجنبه: يفضّل حقائق لم تُطرح، ثم صيغاً جديدة لحقائق سبقت، ثم يعيد السجل.
 * الأسئلة المولّدة آلية؛ ينبغي أن يراجعها مختص قانوني عند الاعتماد عليها في مراجعة أو تدريب رسمي.
 */
class QuizGenerator(private val lawId: String, private val lawTitle: String, articles: List<SourceArticle>) {

    private class Fact(val id: String, val art: String, val text: String) {
        var num: NumSpec? = null
        var act: ActSpec? = null
    }

    private class NumSpec(val phrase: String, val value: Int, val unit: String, val kind: Char)
    private class ActSpec(val phrase: String, val start: Int, val end: Int, val group: Int)
    private class Stmt(val text: String, val isTrue: Boolean, val fact: Fact, val orig: String?, val tag: String)
    private class Tok(val v: String, val s: Int, val e: Int)
    private class Built(val question: QuizQuestion, val facts: List<String>, val sig: String)

    private val facts: List<Fact>
    private val corpus: String
    private val numFacts: List<Fact>
    private val actFacts: List<Fact>

    init {
        val all = ArrayList<Fact>()
        for (a in articles) all.addAll(sentences(a.number, a.text))
        for (f in all) {
            f.num = numericSpec(f.text)
            f.act = actorSpec(f.text)
        }
        facts = all
        corpus = articles.joinToString(" ") { fold(it.text) }
        numFacts = all.filter { it.num != null }
        actFacts = all.filter { it.act != null }
    }

    /** عدد الحقائق المستخرجة (لقياس ثراء القانون كمصدر للأسئلة). */
    val factCount: Int get() = facts.size

    // ───────────────────────── التوليد ─────────────────────────

    /**
     * يولّد [count] سؤالاً. [snap] سجل الأسئلة السابقة لهذا القانون، ويُحدَّث بما طُرح الآن (يحفظه المستدعي).
     * المراحل: (1) حقائق لم تُطرح قط؛ (2) صيغ جديدة لحقائق سبقت؛ (3) تصفير السجل والبدء من جديد.
     */
    fun generate(count: Int, snap: QuizSnapshot, rnd: Random): GeneratedTest {
        val result = ArrayList<Built>()
        val usedInTest = HashSet<String>()
        val sigsInTest = HashSet<String>()
        var reset = false
        for (pass in 1..3) {
            if (pass == 3) {
                snap.facts.clear()
                snap.sigs.clear()
                reset = true
            }
            var tries = 0
            val maxTries = count * 80 + 300
            while (result.size < count && tries < maxTries) {
                tries++
                val b = make(rnd) ?: continue
                if (b.facts.any { it in usedInTest }) continue
                if (pass == 1 && b.facts.any { it in snap.facts }) continue
                if (b.sig in snap.sigs || b.sig in sigsInTest) continue
                result.add(b)
                usedInTest.addAll(b.facts)
                sigsInTest.add(b.sig)
            }
            if (result.size >= count) break
        }
        snap.facts.addAll(usedInTest)
        snap.sigs.addAll(sigsInTest)
        return GeneratedTest(result.map { it.question }.shuffled(rnd), reset)
    }

    private fun make(rnd: Random): Built? {
        val r = rnd.nextDouble()
        val order = when {
            r < 0.55 -> listOf(0)
            r < 0.80 -> listOf(1, 2, 0)
            else -> listOf(2, 1, 0)
        }
        for (k in order) {
            val q = when (k) {
                0 -> truth(rnd)
                1 -> numeric(rnd)
                else -> actor(rnd)
            }
            if (q != null) return q
        }
        return null
    }

    private fun newId(rnd: Random) = "$lawId#g" + java.lang.Long.toHexString(rnd.nextLong())

    private fun weighted(w: IntArray, rnd: Random): Int {
        var r = rnd.nextInt(w.sum())
        for (i in w.indices) {
            if (r < w[i]) return i
            r -= w[i]
        }
        return w.lastIndex
    }

    private fun nat(s: String): List<Int> = s.split(NON_DIGITS).filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: 0 }

    private fun sortedSources(arts: Collection<String>): List<String> =
        arts.toSet().sortedWith(
            compareBy<String>({ nat(it).getOrNull(0) ?: 0 }, { nat(it).getOrNull(1) ?: 0 }, { nat(it).getOrNull(2) ?: 0 }, { it })
        )

    /** أربع عبارات، عدد الصحيح منها 0..4؛ والسؤال إما «أيها صحيح» أو «أيها غير صحيح». */
    private fun truth(rnd: Random): Built? {
        if (facts.size < 8) return null
        val negative = rnd.nextInt(100) < 30
        val t = weighted(intArrayOf(12, 30, 28, 18, 12), rnd)
        val stmts = ArrayList<Stmt>()
        val arts = HashSet<String>()
        var scanned = 0
        while (scanned < 60 && stmts.size < 4) {
            scanned++
            val f = facts[rnd.nextInt(facts.size)]
            if (f.art in arts) continue
            if (stmts.size < t) {
                stmts.add(Stmt(f.text, true, f, null, "t"))
            } else {
                val p = perturb(f, rnd) ?: continue
                stmts.add(Stmt(p.first, false, f, f.text, p.second))
            }
            arts.add(f.art)
        }
        if (stmts.size < 4 || stmts.count { it.isTrue } != t) return null
        val shuffled = stmts.shuffled(rnd)
        val options = shuffled.mapIndexed { i, s -> QuizOption(("abcd"[i]).toString(), s.text) }
        val correct = shuffled.indices.filter { shuffled[it].isTrue != negative }.map { ("abcd"[it]).toString() }.toSet()
        val stem = (if (negative) STEMS_NEG else STEMS_POS)[rnd.nextInt(if (negative) STEMS_NEG.size else STEMS_POS.size)]
            .replace("{law}", lawTitle)
        val origs = shuffled.mapNotNull { it.orig }
        val explanation = if (origs.isNotEmpty())
            "العبارات غير الصحيحة مُعدَّلة عن النص الأصلي، ونصه: " + origs.joinToString("؛ ") { "«$it»" }
        else "جميع العبارات واردة في النص كما هي."
        val q = QuizQuestion(
            id = newId(rnd), lawId = lawId, text = stem, options = options, correct = correct,
            explanation = explanation, sources = sortedSources(shuffled.map { it.fact.art }), multi = true,
        )
        val sig = "T|" + shuffled.map { it.fact.id + (if (it.isTrue) "+" else "-" + it.tag) }.sorted().joinToString(",") + "|" + (if (negative) "n" else "p")
        return Built(q, shuffled.map { it.fact.id }, sig)
    }

    private fun numeric(rnd: Random): Built? {
        if (numFacts.isEmpty()) return null
        val f = numFacts[rnd.nextInt(numFacts.size)]
        val sp = f.num ?: return null
        val cands = (CAND[sp.kind] ?: return null).filter { it != sp.value }
            .sortedBy { abs(it - sp.value) + rnd.nextDouble() * sp.value }
        val none = rnd.nextDouble() < 0.25
        val need = if (none) 3 else 2
        if (cands.size < need) return null
        val right = fmt(sp.value, sp.kind)
        val opts = ArrayList<String>(cands.take(need).map { fmt(it, sp.kind) })
        if (!none) opts.add(right)
        if (opts.toSet().size != opts.size) return null
        opts.shuffle(rnd)
        val stem = LEAD[rnd.nextInt(LEAD.size)].replace("{law}", lawTitle) + "\n«" + f.text.replaceFirst(sp.phrase, "......") + "»"
        val options = opts.mapIndexed { i, s -> QuizOption(("abc"[i]).toString(), s) }
        val correct = if (none) emptySet() else setOf(("abc"[opts.indexOf(right)]).toString())
        val q = QuizQuestion(
            id = newId(rnd), lawId = lawId, text = stem, options = options, correct = correct,
            explanation = "النص: «${f.text}»", sources = listOf(f.art), multi = false,
        )
        return Built(q, listOf(f.id), "N|${f.id}|${if (none) "x" else "o"}|" + opts.sorted().joinToString(","))
    }

    private fun actor(rnd: Random): Built? {
        if (actFacts.isEmpty()) return null
        val f = actFacts[rnd.nextInt(actFacts.size)]
        val sp = f.act ?: return null
        val others = ACTORS[sp.group].filter { it != sp.phrase }.shuffled(rnd)
        val none = rnd.nextDouble() < 0.20
        val need = if (none) 3 else 2
        if (others.size < need) return null
        val opts = ArrayList<String>(others.take(need))
        if (!none) opts.add(sp.phrase)
        opts.shuffle(rnd)
        val stem = LEAD[rnd.nextInt(LEAD.size)].replace("{law}", lawTitle) + "\n«" +
            f.text.substring(0, sp.start) + "......" + f.text.substring(sp.end) + "»"
        val options = opts.mapIndexed { i, s -> QuizOption(("abc"[i]).toString(), s) }
        val correct = if (none) emptySet() else setOf(("abc"[opts.indexOf(sp.phrase)]).toString())
        val q = QuizQuestion(
            id = newId(rnd), lawId = lawId, text = stem, options = options, correct = correct,
            explanation = "النص: «${f.text}»", sources = listOf(f.art), multi = false,
        )
        return Built(q, listOf(f.id), "A|${f.id}|${if (none) "x" else "o"}|" + opts.sorted().joinToString(","))
    }

    // ───────────────────────── استخراج الحقائق ─────────────────────────

    private fun sentences(number: String, text: String): List<Fact> {
        val out = ArrayList<Fact>()
        val units = text.split(SPLIT)
        for ((idx, raw) in units.withIndex()) {
            var u = raw.trim()
            if (u.isEmpty() || LIST_START.containsMatchIn(u) || u[0] in "-•*%" || u.endsWith(":") || u.endsWith("،")) continue
            if (BAD_NUM.containsMatchIn(u) || u.contains(" - ")) continue
            if (BLOCK.any { u.contains(it) }) continue
            u = u.trimEnd('.', '؛', '،', ';', ' ')
            if (u.length > 1 && u[0] == 'و' && u[1] in '\u0621'..'\u064A' && !u.startsWith("وفق")) u = u.substring(1)
            val words = u.split(WS)
            if (u.length !in 35..210 || words.size < 5) continue
            if (BAD_START.containsMatchIn(u)) continue
            if (words.last() in BAD_END) continue
            out.add(Fact("$number#$idx", number, u))
        }
        return out
    }

    private fun numericSpec(text: String): NumSpec? {
        val all = numericAll(text)
        return if (all.size == 1) all[0] else null
    }

    private fun numericAll(text: String): List<NumSpec> {
        val toks = TOK.findAll(text).map { Tok(it.value, it.range.first, it.range.last + 1) }.toList()
        val res = ArrayList<NumSpec>()
        for (i in toks.indices) {
            if (i == 0) continue
            val t = toks[i]
            val kind = UNITS[fold(t.v)] ?: continue
            val j = i - 1
            val t0 = toks[j]
            var value: Int? = null
            var start = t0.s
            if (DIGIT_TOK.matches(t0.v)) {
                value = t0.v.filter { it.isDigit() }.toIntOrNull()
                var k = j - 1
                while (k >= 0 && k >= j - 2 && NUMS.containsKey(fold(toks[k].v))) {
                    start = toks[k].s
                    k--
                }
            } else if (NUMS.containsKey(fold(t0.v))) {
                var v = NUMS[fold(t0.v)]!!
                start = t0.s
                if (j >= 1 && fold(t0.v) in TEN_WORDS) {
                    val prev = NUMS[fold(toks[j - 1].v)]
                    if (prev != null && prev in 1..9) {
                        v = 10 + prev
                        start = toks[j - 1].s
                    }
                }
                value = v
            }
            if (value == null || value <= 0 || start < 10) continue
            res.add(NumSpec(text.substring(start, t.e), value, t.v, kind))
        }
        return res
    }

    private fun actorSpec(text: String): ActSpec? {
        class Hit(val s: Int, val e: Int, val a: String, val g: Int)
        val hits = ArrayList<Hit>()
        for ((gi, g) in ACTORS.withIndex()) {
            for (a in g) {
                val re = ACTOR_RES[a] ?: continue
                for (m in re.findAll(text)) hits.add(Hit(m.range.first, m.range.last + 1, a, gi))
            }
        }
        hits.sortWith(compareBy<Hit>({ it.s }, { -(it.e - it.s) }))
        val res = ArrayList<Hit>()
        for (h in hits) {
            if (res.any { !(h.e <= it.s || h.s >= it.e) }) return null
            res.add(h)
        }
        if (res.size != 1) return null
        val h = res[0]
        val after = text.substring(h.e, minOf(text.length, h.e + 14))
        if (AFTER_ADJ.containsMatchIn(after) || h.s < 8) return null
        return ActSpec(h.a, h.s, h.e, h.g)
    }

    // ───────────────────────── تعديل الجمل (العبارات الخاطئة) ─────────────────────────

    private fun perturb(f: Fact, rnd: Random): Pair<String, String>? {
        val kinds = mutableListOf(0, 1, 2, 3).also { it.shuffle(rnd) }
        for (k in kinds) {
            val r = when (k) {
                0 -> pDeontic(f.text, rnd)
                1 -> pNumber(f, rnd)
                2 -> pActor(f, rnd)
                else -> pAnto(f.text, rnd)
            }
            if (r != null && r.first != f.text && !corpus.contains(fold(r.first))) return r
        }
        return null
    }

    private fun pDeontic(t: String, rnd: Random): Pair<String, String>? {
        if (t.contains("إلا") || t.contains("ما لم") || t.contains("غير أن")) return null
        if (NEG_COUNT.findAll(t).count() > 1) return null
        class Opt(val s: Int, val e: Int, val rep: String)
        val opts = ArrayList<Opt>()
        for (v in DEONTIC) {
            val neg = NEG_RES[v]?.find(t)
            if (neg != null) {
                opts.add(Opt(neg.range.first, neg.range.last + 1, v))
                continue
            }
            val m = WORD_RES[v]?.find(t)
            if (m != null && !PREV_NEG.containsMatchIn(t.substring(0, m.range.first))) {
                opts.add(Opt(m.range.first, m.range.last + 1, "لا $v"))
            }
        }
        if (opts.isEmpty()) return null
        val o = opts[rnd.nextInt(opts.size)]
        return Pair(t.substring(0, o.s) + o.rep + t.substring(o.e), "d")
    }

    private fun pNumber(f: Fact, rnd: Random): Pair<String, String>? {
        val sp = f.num ?: return null
        val ds = (CAND[sp.kind] ?: return null).filter { it != sp.value }
        if (ds.isEmpty()) return null
        val v = ds[rnd.nextInt(ds.size)]
        return Pair(f.text.replaceFirst(sp.phrase, fmt(v, sp.kind)), "n")
    }

    private fun pActor(f: Fact, rnd: Random): Pair<String, String>? {
        val sp = f.act ?: return null
        val g = ACTORS[sp.group].filter { it != sp.phrase }
        if (g.isEmpty()) return null
        val n = g[rnd.nextInt(g.size)]
        return Pair(f.text.substring(0, sp.start) + n + f.text.substring(sp.end), "a")
    }

    private fun pAnto(t: String, rnd: Random): Pair<String, String>? {
        class Opt(val s: Int, val e: Int, val rep: String)
        val opts = ArrayList<Opt>()
        for ((a, b) in ANTONYMS) {
            for ((x, y) in listOf(a to b, b to a)) {
                val m = WORD_RES.getOrPut(x) { wordRe(x) }.find(t)
                if (m != null) opts.add(Opt(m.range.first, m.range.last + 1, y))
            }
        }
        if (opts.isEmpty()) return null
        val o = opts[rnd.nextInt(opts.size)]
        return Pair(t.substring(0, o.s) + o.rep + t.substring(o.e), "o")
    }

    // ───────────────────────── ثوابت ─────────────────────────

    private companion object {
        const val AR = "\u0621-\u064A"
        const val DIACRITICS = "[\u064B-\u065F\u0640\u0670]"

        private val DIAC_RE = Regex(DIACRITICS)
        private val WS_RE = Regex("\\s+")

        fun fold(s: String): String =
            s.replace(DIAC_RE, "")
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ى', 'ي').replace('ة', 'ه')
                .replace(WS_RE, " ").trim()

        fun wordRe(w: String) = Regex("(?<![$AR])${Regex.escape(w)}(?![$AR])")

        val SPLIT = Regex("(?<=[.؟!])\\s+|\\n+")
        val WS = Regex("\\s+")
        val NON_DIGITS = Regex("\\D+")
        val LIST_START = Regex("^([0-9٠-٩]{1,3}\\s*[-–.)ـ]|[أ-ي]\\s*[-–.)ـ]|\\()")
        val BAD_NUM = Regex("\\d{4}|رقم|\\d+\\s*-\\s*\\d+")
        val BAD_START = Regex("^(غير أن|إلا أن|لكن|كما|ثم|أما|ومع|فإن|فإذا|فلا|فيجب|فعلى|فقد|فلم|فيكون|فتكون|هذا|هذه|ذلك|تلك|هو |هي |أولا|ثانيا|ثالثا|رابعا|خامسا|مع ذلك|على العكس|كذلك|وكذلك|حينئذ|وإلا|بيد أن|عدا|أيضا)")
        val BAD_END = setOf("من", "في", "على", "إلى", "أو", "و", "عن", "كل", "أن", "التي", "الذي", "بين", "مع", "لدى", "عند", "ذات", "ذي")
        val BLOCK = listOf(
            "المادة", "الفصل", "المواد", "الفصول", "السابق", "السالف", "أعلاه", "أدناه", "المذكور", "المشار",
            "الفقرة", "البند", "ملغى", "ملغاة", "الأولى", "الثانية", "الثالثة", "بعده", "بعدها",
        )

        val TOK = Regex("[$AR]+|\\(\\d+\\)|\\d+")
        val DIGIT_TOK = Regex("^\\(\\d+\\)$|^\\d+$")
        val TEN_WORDS = setOf("عشر", "عشره")
        val NUMS: Map<String, Int> = mapOf(
            "واحد" to 1, "واحده" to 1, "اثنان" to 2, "اثنين" to 2, "اثنا" to 2, "اثني" to 2, "اثنتان" to 2, "اثنتين" to 2, "اثنتا" to 2, "اثنتي" to 2,
            "ثلاث" to 3, "ثلاثه" to 3, "اربع" to 4, "اربعه" to 4, "خمس" to 5, "خمسه" to 5, "ست" to 6, "سته" to 6,
            "سبع" to 7, "سبعه" to 7, "ثماني" to 8, "ثمان" to 8, "ثمانيه" to 8, "تسع" to 9, "تسعه" to 9,
            "عشر" to 10, "عشره" to 10, "عشرين" to 20, "عشرون" to 20, "ثلاثين" to 30, "ثلاثون" to 30,
            "اربعين" to 40, "اربعون" to 40, "خمسين" to 50, "خمسون" to 50, "ستين" to 60, "ستون" to 60,
            "سبعين" to 70, "سبعون" to 70, "ثمانين" to 80, "ثمانون" to 80, "تسعين" to 90, "تسعون" to 90,
            "مايه" to 100, "ميه" to 100, "مايتي" to 200, "مايتا" to 200,
        )
        val UNITS: Map<String, Char> = mapOf(
            "يوم" to 'd', "يوما" to 'd', "ايام" to 'd', "شهر" to 'm', "شهرا" to 'm', "اشهر" to 'm', "شهور" to 'm',
            "سنه" to 'y', "سنوات" to 'y', "ساعه" to 'h', "ساعات" to 'h', "اسبوع" to 'w', "اسابيع" to 'w',
            "درهم" to 'c', "دراهم" to 'c',
        )
        val CAND: Map<Char, List<Int>> = mapOf(
            'd' to listOf(3, 5, 8, 10, 15, 20, 30, 45, 60, 90),
            'm' to listOf(1, 2, 3, 4, 6, 12),
            'y' to listOf(1, 2, 3, 4, 5, 10, 15, 20),
            'h' to listOf(8, 12, 24, 48, 72),
            'w' to listOf(1, 2, 3, 4),
            'c' to listOf(100, 500, 1000, 5000, 10000, 20000, 50000),
        )

        /** صيغة العدد مع الوحدة بنحو سليم: 1 ← «يوم واحد»، 2 ← «يومان»، 3..10 ← جمع، 11+ ← مفرد منصوب. */
        fun fmt(v: Int, kind: Char): String {
            val forms = when (kind) {
                'd' -> arrayOf("يوما", "أيام", "يوم", "يومان")
                'm' -> arrayOf("شهرا", "أشهر", "شهر", "شهران")
                'y' -> arrayOf("سنة", "سنوات", "سنة", "سنتان")
                'h' -> arrayOf("ساعة", "ساعات", "ساعة", "ساعتان")
                'w' -> arrayOf("أسبوعا", "أسابيع", "أسبوع", "أسبوعان")
                else -> arrayOf("درهما", "دراهم", "درهم", "درهمان")
            }
            return when {
                v == 1 -> if (kind == 'y') "سنة واحدة" else forms[2] + " واحد"
                v == 2 -> forms[3]
                v in 3..10 -> "$v ${forms[1]}"
                else -> "$v ${forms[0]}"
            }
        }

        val ACTORS: List<List<String>> = listOf(
            listOf("المحكمة الابتدائية", "محكمة الاستئناف", "محكمة النقض", "المحكمة الإدارية", "المحكمة التجارية"),
            listOf("رئيس المحكمة", "الرئيس الأول", "قاضي التنفيذ", "قاضي التحقيق", "النيابة العامة", "وكيل الملك", "الوكيل العام للملك", "القاضي المقرر"),
            listOf("النقيب", "مجلس الهيئة", "الجمعية العامة", "الموثق", "العدل", "كاتب الضبط", "المحافظ على الأملاك العقارية"),
            listOf("المشغل", "الأجير"),
            listOf("الدائن", "المدين"),
            listOf("الزوج", "الزوجة"),
            listOf("المؤمن له", "المؤمن"),
        )
        val ACTOR_RES: Map<String, Regex> = ACTORS.flatten().associateWith { wordRe(it) }
        val AFTER_ADJ = Regex("^\\s+(الابتدائية|الإدارية|التجارية|الاستئنافية|الدستورية|الاجتماعية)")

        val DEONTIC = listOf(
            "يجوز", "يمكن", "يحق", "يجب", "يتعين", "يلزم", "تقبل", "يقبل", "تسري", "يسري", "يترتب", "يعتبر", "تعتبر",
            "يعتد", "ينتج", "تنتج", "يؤثر", "تؤثر", "يستحق", "تستحق", "يسقط", "تسقط", "ينقضي", "تنقضي", "يبطل", "تبطل",
            "يجبر", "تلزم", "يلتزم", "يمنع",
        )
        val WORD_RES: MutableMap<String, Regex> = DEONTIC.associateWith { wordRe(it) }.toMutableMap()
        val NEG_RES: Map<String, Regex> = DEONTIC.associateWith { Regex("(?<![$AR])لا ${Regex.escape(it)}(?![$AR])") }
        val NEG_COUNT = Regex("(?<![$AR])ولا(?![$AR])|(?<![$AR])لا(?![$AR])")
        val PREV_NEG = Regex("(?<![$AR])لا\\s*$")
        val ANTONYMS = listOf("قبل" to "بعد", "الأقل" to "الأكثر", "أقل" to "أكثر", "أقصى" to "أدنى", "المطلقة" to "النسبية")

        val STEMS_POS = listOf(
            "أي العبارات التالية صحيحة وفق {law}؟",
            "حدّد العبارات الصحيحة مما يلي بحسب {law}:",
            "اختر العبارات التي تتفق مع أحكام {law}:",
            "أي العبارات الآتية تعبّر عن حكم وارد في {law}؟",
        )
        val STEMS_NEG = listOf(
            "أي العبارات التالية غير صحيحة وفق {law}؟",
            "حدّد العبارات المخالفة لأحكام {law}:",
            "أي العبارات الآتية لا تتفق مع أحكام {law}؟",
        )
        val LEAD = listOf(
            "أكمل العبارة الآتية وفق {law}:",
            "اختر الإجابة التي تُتمّ النص الآتي من {law}:",
            "وفق {law}، أكمل ما يأتي:",
        )
    }
}

/** يحتفظ بمولّد لكل قانون في الذاكرة (استخراج الحقائق يتم مرة واحدة ويُعاد إذا تغيّر نص القانون). */
object QuizGenerators {
    private val cache = HashMap<String, Pair<Int, QuizGenerator>>()

    @Synchronized
    fun get(lawId: String, lawTitle: String, articles: List<SourceArticle>): QuizGenerator {
        val sig = articles.size * 31 + articles.sumOf { it.text.length }
        val c = cache[lawId]
        if (c != null && c.first == sig) return c.second
        val g = QuizGenerator(lawId, lawTitle, articles)
        cache[lawId] = Pair(sig, g)
        return g
    }
}
