package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathExtrasTest {

    @Test fun percentOf() {
        assertEquals(20.0, MathExtras.percentOf(100.0, 20.0), 0.0)
    }

    @Test fun whatPercent() {
        assertEquals(20.0, MathExtras.whatPercent(30.0, 150.0)!!, 0.0001)
        assertNull(MathExtras.whatPercent(1.0, 0.0))
    }

    @Test fun percentChange() {
        assertEquals(50.0, MathExtras.percentChange(100.0, 150.0)!!, 0.0001)
        assertEquals(-25.0, MathExtras.percentChange(100.0, 75.0)!!, 0.0001)
        assertNull(MathExtras.percentChange(0.0, 5.0))
    }

    @Test fun squareRoot() {
        assertEquals(12.0, MathExtras.squareRoot(144.0)!!, 0.0)
        assertNull(MathExtras.squareRoot(-1.0))
    }

    @Test fun power() {
        assertEquals(125.0, MathExtras.power(5.0, 3.0), 0.0)
    }

    @Test fun factorial() {
        assertEquals(3628800L, MathExtras.factorial(10))
        assertEquals(1L, MathExtras.factorial(0))
        assertNull(MathExtras.factorial(21))
        assertNull(MathExtras.factorial(-1))
    }

    @Test fun average() {
        assertEquals(20.0, MathExtras.average(listOf(10.0, 20.0, 30.0))!!, 0.0)
        assertNull(MathExtras.average(emptyList()))
    }
}
