package ma.juris.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

class FontChoice(val key: String, val label: String)

/**
 * خطوط القراءة: «الافتراضي» و«Serif» من النظام، وأي خط تضعه في `app/src/main/assets/fonts/`
 * (ملفات .ttf أو .otf) يظهر تلقائياً في الإعدادات باسم الملف، دون أي تعديل في الكود.
 * مثال: `Sakkal_Majalla.ttf` يظهر باسم «Sakkal Majalla».
 */
object ReaderFonts {
    private val cache = HashMap<String, FontFamily>()

    fun available(ctx: Context): List<FontChoice> {
        val custom = (ctx.assets.list("fonts") ?: emptyArray())
            .filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) }
            .sorted()
            .map { FontChoice(it, it.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()) }
        return listOf(FontChoice("default", "الافتراضي"), FontChoice("serif", "Serif (مزخرف)")) + custom
    }

    /** يرجع عائلة الخط؛ إن فُقد الملف أو تعذّر تحميله يرجع الخط الافتراضي دون أن ينهار التطبيق. */
    fun resolve(ctx: Context, key: String): FontFamily = synchronized(cache) {
        when (key) {
            "default" -> FontFamily.Default
            "serif" -> FontFamily.Serif
            else -> cache.getOrPut(key) {
                try {
                    FontFamily(Typeface.createFromAsset(ctx.assets, "fonts/$key"))
                } catch (e: Exception) {
                    FontFamily.Default
                }
            }
        }
    }
}
