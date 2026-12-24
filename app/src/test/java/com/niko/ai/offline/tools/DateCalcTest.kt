package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateCalcTest {

    @Test fun daysUntilLaterThisYear() {
        assertEquals(1L, DateCalc.daysUntilNext(LocalDate.of(2026, 12, 24), 12, 25))
    }

    @Test fun daysUntilWrapsToNextYear() {
        // 2026-12-24 -> 2027-01-01 is 8 days.
        assertEquals(8L, DateCalc.daysUntilNext(LocalDate.of(2026, 12, 24), 1, 1))
    }

    @Test fun daysUntilToday() {
        assertEquals(0L, DateCalc.daysUntilNext(LocalDate.of(2026, 6, 15), 6, 15))
    }

    @Test fun invalidDatesReturnNull() {
        assertNull(DateCalc.daysUntilNext(LocalDate.of(2026, 1, 1), 13, 1))
        assertNull(DateCalc.daysUntilNext(LocalDate.of(2026, 1, 1), 2, 30))
    }

    @Test fun dateAfterAndTurkishFormat() {
        val d = DateCalc.dateAfter(LocalDate.of(2026, 12, 24), 10)
        assertEquals(LocalDate.of(2027, 1, 3), d)
        assertTrue(DateCalc.formatTr(d).contains("Ocak 2027"))
    }

    @Test fun monthFromTurkishName() {
        assertEquals(3, DateCalc.monthFromTr("mart"))
        assertEquals(12, DateCalc.monthFromTr("aralik"))
        assertNull(DateCalc.monthFromTr("xyz"))
    }
}
