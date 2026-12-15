package cn.ppps.forwarder.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DigitsUtilsTest {

    @Test
    fun convertsPersianAndArabicDigitsToAscii() {
        assertEquals("09121234567", DigitsUtils.toAsciiDigits("\u06F0\u06F9\u06F1\u06F2\u06F1\u06F2\u06F3\u06F4\u06F5\u06F6\u06F7"))
        assertEquals("2026-12-15", DigitsUtils.toAsciiDigits("\u0662\u0660\u0662\u0666-\u0661\u0662-\u0661\u0665"))
    }

    @Test
    fun keepsLatinTextAndPunctuationUntouched() {
        assertEquals("127.0.0.1:5000", DigitsUtils.toAsciiDigits("127.0.0.1:5000"))
        assertEquals("https://example.com/a?b=1", DigitsUtils.toAsciiDigits("https://example.com/a?b=1"))
    }

    @Test
    fun parsesNumbersTypedWithPersianDigits() {
        assertEquals(8080, DigitsUtils.parseIntOrNull("\u06F8\u06F0\u06F8\u06F0"))
        assertEquals(12.5, DigitsUtils.parseDoubleOrNull("\u06F1\u06F2.\u06F5")!!, 0.0)
        assertEquals(1234567890123L, DigitsUtils.parseLongOrNull("\u06F1\u06F2\u06F3\u06F4\u06F5\u06F6\u06F7\u06F8\u06F9\u06F0\u06F1\u06F2\u06F3"))
    }

    @Test
    fun returnsNullForInvalidNumbers() {
        assertNull(DigitsUtils.parseIntOrNull("abc"))
        assertNull(DigitsUtils.parseDoubleOrNull(""))
    }
}
