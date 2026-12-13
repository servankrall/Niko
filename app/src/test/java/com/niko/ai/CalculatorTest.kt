package com.niko.ai

import com.niko.ai.offline.Calculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {

    @Test
    fun addition() {
        assertEquals(8.0, Calculator.tryEvaluate("5 + 3")!!, 0.0001)
    }

    @Test
    fun precedenceAndParens() {
        assertEquals(14.0, Calculator.tryEvaluate("2 + 3 * 4")!!, 0.0001)
        assertEquals(20.0, Calculator.tryEvaluate("(2 + 3) * 4")!!, 0.0001)
    }

    @Test
    fun turkishDecimalAndTimes() {
        assertEquals(7.5, Calculator.tryEvaluate("2,5 x 3")!!, 0.0001)
    }

    @Test
    fun division() {
        assertEquals(2.5, Calculator.tryEvaluate("10 / 4")!!, 0.0001)
    }

    @Test
    fun invalidReturnsNull() {
        assertNull(Calculator.tryEvaluate("merhaba"))
        assertNull(Calculator.tryEvaluate(""))
    }
}
