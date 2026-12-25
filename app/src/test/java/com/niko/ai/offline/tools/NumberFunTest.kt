package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberFunTest {

    @Test fun toRoman() {
        assertEquals("MMXXIV", NumberFun.toRoman(2024))
        assertEquals("IV", NumberFun.toRoman(4))
        assertEquals("MCMXCIV", NumberFun.toRoman(1994))
    }

    @Test fun toRomanBounds() {
        assertNull(NumberFun.toRoman(0))
        assertNull(NumberFun.toRoman(4000))
    }

    @Test fun fromRoman() {
        assertEquals(1994, NumberFun.fromRoman("MCMXCIV"))
        assertEquals(2024, NumberFun.fromRoman("mmxxiv"))
    }

    @Test fun fromRomanInvalid() {
        assertNull(NumberFun.fromRoman("IIII"))
        assertNull(NumberFun.fromRoman("ABC"))
        assertNull(NumberFun.fromRoman(""))
    }

    @Test fun turkishWords() {
        assertEquals("sıfır", NumberFun.toTurkishWords(0))
        assertEquals("bin iki yüz otuz dört", NumberFun.toTurkishWords(1234))
        assertEquals("yüz", NumberFun.toTurkishWords(100))
        assertEquals("bin", NumberFun.toTurkishWords(1000))
        assertEquals("iki bin", NumberFun.toTurkishWords(2000))
        assertEquals("bir milyon", NumberFun.toTurkishWords(1_000_000))
    }

    @Test fun turkishWordsBounds() {
        assertNull(NumberFun.toTurkishWords(-1))
        assertNull(NumberFun.toTurkishWords(1_000_000_000_000L))
    }
}
