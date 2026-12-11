package ma.juris.core

/**
 * عدد المواد المعروض لكل قانون:
 *  - المواد العادية (رقم صحيح فقط: 12) تُحتسب.
 *  - المواد المكررة والفرعية («12 مكرر»، «12-1»، «2.1») لا تُحتسب.
 *  - استثناء: إذا بلغت المكررات/الفرعية التابعة لرقم واحد [GROUP_THRESHOLD] أو أكثر احتُسبت كلها مادة واحدة.
 *  - الأقسام غير الرقمية (مثل «تصدير» في الدستور) لا تُحتسب.
 */
object ArticleCounter {
    const val GROUP_THRESHOLD = 20

    private val lead = Regex("^(\\d+)\\s*(.*)$")
    private const val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

    private fun latin(s: String): String = buildString {
        for (c in s.trim()) {
            val i = arabicDigits.indexOf(c)
            append(if (i >= 0) ('0' + i) else c)
        }
    }

    fun count(numbers: List<String>): Int {
        var base = 0
        val variants = HashMap<String, Int>()
        for (raw in numbers) {
            val m = lead.find(latin(raw)) ?: continue
            if (m.groupValues[2].isBlank()) base++ else variants.merge(m.groupValues[1], 1, Int::plus)
        }
        val groups = variants.values.count { it >= GROUP_THRESHOLD }
        // لا نُرجع صفراً أبداً لقانون فيه مواد، كي لا يُخفى عن القوائم.
        return maxOf(base + groups, if (numbers.isEmpty()) 0 else 1)
    }

    /** الرقم الأساسي لمادة («12 مكرر» ← 12) أو null للأقسام غير الرقمية. */
    fun baseNumber(number: String): String? = lead.find(latin(number))?.groupValues?.get(1)
}
