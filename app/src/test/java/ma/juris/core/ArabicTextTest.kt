package ma.juris.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextTest {
    @Test fun normalizationIgnoresDiacriticsAndHamza() {
        assertEquals(ArabicText.normalize("إجراءات"), ArabicText.normalize("اجراءات"))
        assertEquals(ArabicText.normalize("الأسرة"), ArabicText.normalize("الاسره"))
        assertEquals(ArabicText.normalize("على"), ArabicText.normalize("علي"))
        assertEquals("الماده 123", ArabicText.normalize("المادة ١٢٣"))
    }

    @Test fun articleKeysAreUnified() {
        assertEquals("12", ArabicText.articleKey("المادة 12"))
        assertEquals("12", ArabicText.articleKey("١٢"))
        assertEquals("12 مكرر", ArabicText.articleKey("12 مكررة"))
        assertEquals("12 مكرر", ArabicText.articleKey("12مكرر"))
        assertEquals("304", ArabicText.articleKey("الفصل ٣٠٤"))
    }

    @Test fun snippetHighlightsMatchDespiteDiacritics() {
        val text = "تَسْقُطُ الدعوى بالتقادم بعد مرور المدة القانونية."
        val sn = ArabicText.snippet(text, ArabicText.terms("التقادم"))
        assertTrue(sn.highlights.isNotEmpty())
        assertTrue(sn.highlights.all { ArabicText.normalize(sn.text.substring(it.first, it.last + 1)).contains("التقادم") })
    }

    @Test fun excerptCutsAtWordBoundary() {
        assertEquals("a b c", ArabicText.excerpt("a b c", 3))
        assertEquals("a b …", ArabicText.excerpt("a b c d", 2))
    }

    @Test fun searchToleratesLamAlefInversionFromPdfExtraction() {
        assertEquals(ArabicText.normalize("لا يجوز"), ArabicText.normalize("ال يجوز"))
        assertEquals(ArabicText.normalize("إصلاح"), ArabicText.normalize("إصالح"))
        assertEquals(ArabicText.normalize("لأحكام"), ArabicText.normalize("ألحكام"))
    }
}
