package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HealthCalcTest {

    @Test fun bmiNormal() {
        val b = HealthCalc.bmi(75.0, 180.0)!!
        assertEquals(23.15, b.value, 0.01)
        assertEquals("normal", b.category)
    }

    @Test fun bmiCategories() {
        assertEquals("zayıf", HealthCalc.bmi(45.0, 170.0)!!.category)
        assertEquals("fazla kilolu", HealthCalc.bmi(80.0, 170.0)!!.category)
        assertEquals("obez", HealthCalc.bmi(100.0, 170.0)!!.category)
    }

    @Test fun bmiInvalid() {
        assertNull(HealthCalc.bmi(0.0, 170.0))
        assertNull(HealthCalc.bmi(70.0, 0.0))
    }

    @Test fun age() {
        assertEquals(26, HealthCalc.ageInYears(LocalDate.of(2000, 3, 15), LocalDate.of(2026, 12, 25)))
        assertEquals(25, HealthCalc.ageInYears(LocalDate.of(2000, 3, 15), LocalDate.of(2026, 3, 14)))
    }

    @Test fun ageInFutureIsNull() {
        assertNull(HealthCalc.ageInYears(LocalDate.of(2030, 1, 1), LocalDate.of(2026, 1, 1)))
    }
}
