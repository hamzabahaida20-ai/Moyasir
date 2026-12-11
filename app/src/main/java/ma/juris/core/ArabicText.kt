package ma.juris.core

/**
 * أدوات معالجة النص العربي للبحث: إزالة التشكيل والتطويل، توحيد الهمزات والألف والياء والتاء المربوطة،
 * وتحويل الأرقام الهندية إلى لاتينية. التحويل يحافظ على موضع كل حرف عبر خريطة [Normalized.map]
 * حتى يمكن إبراز نتائج البحث في النص الأصلي.
 */
object ArabicText {
    /** يُرفع كلما تغيّر التطبيع، فتُعاد فهرسة الحزم المضمّنة تلقائياً. */
    const val NORM_VERSION = 2


    class Normalized(val text: String, val map: IntArray)

    private fun isIgnorable(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640' ||
            c in '\u06D6'..'\u06ED' || c == '\u200E' || c == '\u200F' ||
            c == '\u200C' || c == '\u200D' || c == '\u061C'

    private fun mapChar(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', '\u0671' -> 'ا'
        'ى', 'ئ', '\u06CC' -> 'ي'
        'ؤ' -> 'و'
        'ة' -> 'ه'
        '\u06A9' -> 'ك'
        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
        else -> c
    }

    fun normalizeWithMap(s: String): Normalized {
        val sb = StringBuilder(s.length)
        val map = IntArray(s.length)
        var n = 0
        var lastSpace = true
        for (i in s.indices) {
            val c = s[i]
            if (isIgnorable(c)) continue
            if (c.isWhitespace()) {
                if (!lastSpace) {
                    sb.append(' ')
                    map[n++] = i
                    lastSpace = true
                }
                continue
            }
            sb.append(mapChar(c))
            map[n++] = i
            lastSpace = false
        }
        // نصوص كثيرة مستخرجة من PDF قلبت (لا) إلى (ال) داخل الكلمات؛ نوحّد الصيغتين في الفهرس والاستعلام
        // معاً (التبديل لا يغيّر الطول فتبقى خريطة المواضع صحيحة) فيجد البحث «لا يجوز» و«ال يجوز» و«إصلاح» و«إصالح».
        var j = 0
        while (j < sb.length - 1) {
            if (sb[j] == 'ل' && sb[j + 1] == 'ا') {
                sb.setCharAt(j, 'ا'); sb.setCharAt(j + 1, 'ل'); j += 2
            } else j++
        }
        return Normalized(sb.toString(), map.copyOf(n))
    }

    fun normalize(s: String): String = normalizeWithMap(s).text.trim()

    private val ws = Regex("\\s+")

    fun words(s: String): List<String> = s.trim().split(ws).filter { it.isNotEmpty() }

    /** أول [maxWords] كلمة من النص مع «…» إن كان أطول. */
    fun excerpt(text: String, maxWords: Int): String {
        val w = words(text)
        return if (w.size <= maxWords) w.joinToString(" ") else w.take(maxWords).joinToString(" ") + " …"
    }

    /** كلمات البحث بعد التوحيد، بلا تكرار. */
    fun terms(query: String): List<String> =
        normalize(query).split(' ').filter { it.isNotEmpty() }.distinct()

    private val prefixRe = Regex("^(الماده|الفصل|ماده|فصل)\\s*")
    private val digitLetter = Regex("(\\d)([^\\d\\s\\-/])")
    private val punct = Regex("[.:،,;؛)(]+")
    private val spaces = Regex("\\s+")

    /**
     * مفتاح موحّد لرقم المادة: "المادة ١٢ مكررة" و "12 مكرر" و "12مكرر" تعطي كلها "12 مكرر".
     */
    fun articleKey(raw: String): String {
        var s = normalize(raw)
        s = prefixRe.replace(s, "")
        s = digitLetter.replace(s, "\$1 \$2")
        s = s.replace("مكرره", "مكرر")
        s = punct.replace(s, " ")
        return spaces.replace(s, " ").trim()
    }

    fun leadingNumber(key: String): Int? = Regex("^\\d+").find(key)?.value?.toIntOrNull()

    /** يهرّب محارف LIKE الخاصة (يُستعمل مع ESCAPE '\'). */
    fun escapeLike(s: String): String =
        s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    /** مقتطف حول أول ظهور لكلمات البحث، مع مواضع الإبراز داخل المقتطف. */
    class Snippet(val text: String, val highlights: List<IntRange>)

    fun snippet(text: String, terms: List<String>, before: Int = 50, after: Int = 130): Snippet {
        val n = normalizeWithMap(text)
        val firstIdx = terms.map { n.text.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (firstIdx == null || n.map.isEmpty()) {
            val head = text.trim().take(before + after)
            return Snippet(if (text.trim().length > head.length) "$head …" else head, emptyList())
        }
        val ns = maxOf(0, firstIdx - before)
        val ne = minOf(n.text.length, firstIdx + after)
        val os = n.map[ns]
        val oe = if (ne >= n.map.size) text.length else n.map[ne]
        val prefix = if (os > 0) "… " else ""
        val suffix = if (oe < text.length) " …" else ""
        val body = text.substring(os, oe)
        val ranges = ArrayList<IntRange>()
        for (t in terms) {
            var i = n.text.indexOf(t, ns)
            while (i >= 0 && i + t.length <= ne) {
                val s = n.map[i] - os + prefix.length
                val e = n.map[i + t.length - 1] - os + prefix.length + 1
                if (s in 0 until e && e <= prefix.length + body.length) ranges.add(s until e)
                i = n.text.indexOf(t, i + t.length)
            }
        }
        return Snippet(prefix + body + suffix, ranges)
    }
}
