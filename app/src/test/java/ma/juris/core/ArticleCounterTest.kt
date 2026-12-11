package ma.juris.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArticleCounterTest {
    @Test fun repeatedAndSubArticlesAreNotCounted() {
        assertEquals(4, ArticleCounter.count(listOf("1", "2", "2 مكرر", "3", "4", "4-1", "4.2")))
    }

    @Test fun twentyOrMoreVariantsOfOneNumberCountAsOneArticle() {
        val nums = listOf("1", "2") + (1..20).map { "2-$it" }
        assertEquals(3, ArticleCounter.count(nums))
        val nineteen = listOf("1", "2") + (1..19).map { "2-$it" }
        assertEquals(2, ArticleCounter.count(nineteen))
    }

    @Test fun nonNumericSectionsAreNotCounted() {
        assertEquals(2, ArticleCounter.count(listOf("تصدير", "1", "2")))
    }

    @Test fun arabicIndicDigitsAndBaseNumber() {
        assertEquals(2, ArticleCounter.count(listOf("١", "٢")))
        assertEquals("12", ArticleCounter.baseNumber("12 مكرر"))
        assertNull(ArticleCounter.baseNumber("تصدير"))
    }
}
