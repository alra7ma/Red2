package com.example

import com.example.data.parser.CounterTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CounterTextParserTest {

    @Test
    fun `parses showing range of total pattern`() {
        assertEquals(154, CounterTextParser.parseTotalCount("Showing 1 - 12 of 154"))
        assertEquals(1240, CounterTextParser.parseTotalCount("1-12 of 1,240 numbers"))
        assertEquals(89, CounterTextParser.parseTotalCount("عرض 1 - 12 من 89"))
    }

    @Test
    fun `parses arabic indic digits in bottom counter`() {
        assertEquals(185, CounterTextParser.parseTotalCount("عرض ١ - ١٢ من ١٨٥"))
        assertEquals(42, CounterTextParser.parseTotalCount("إجمالي: ٤٢ رقم"))
    }

    @Test
    fun `parses labeled total and results counts`() {
        assertEquals(310, CounterTextParser.parseTotalCount("310 Numbers available"))
        assertEquals(95, CounterTextParser.parseTotalCount("Total: 95"))
        assertEquals(64, CounterTextParser.parseTotalCount("64 Results"))
    }

    @Test
    fun `ignores phone numbers and currency amounts`() {
        assertNull(CounterTextParser.parseTotalCount("01012345678"))
        assertNull(CounterTextParser.parseTotalCount("010 1234 5678"))
        assertNull(CounterTextParser.parseTotalCount("EGP 500", allowStandaloneInteger = true))
    }

    @Test
    fun `ignores standalone page of total unless allowed`() {
        assertNull(CounterTextParser.parseTotalCount("Page 1 of 12"))
        assertEquals(144, CounterTextParser.parseTotalCount("Page 1 of 12 - 144 numbers"))
    }

    @Test
    fun `parses standalone integer when custom selector locked`() {
        assertEquals(207, CounterTextParser.parseTotalCount("207", allowStandaloneInteger = true))
        assertEquals(207, CounterTextParser.parseTotalCount("12 / 207", allowStandaloneInteger = true))
    }
}
