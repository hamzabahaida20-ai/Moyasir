package ma.juris.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DigitsTest {
    @Test fun convertsArabicIndicDigitsToLatinAndDropsOthers() {
        assertEquals("123", digitsOnly("١٢٣"))
        assertEquals("45", digitsOnly("۴5"))
        assertEquals("12", digitsOnly("1a2 مكرر"))
    }
}
