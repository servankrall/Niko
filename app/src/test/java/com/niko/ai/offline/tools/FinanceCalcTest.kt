package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceCalcTest {

    @Test fun splitNoTip() {
        val s = FinanceCalc.splitBill(150.0, 3)!!
        assertEquals(50.0, s.perPerson, 0.0001)
        assertEquals(150.0, s.totalWithTip, 0.0001)
    }

    @Test fun splitWithTip() {
        val s = FinanceCalc.splitBill(200.0, 4, 10.0)!!
        assertEquals(220.0, s.totalWithTip, 0.0001)
        assertEquals(55.0, s.perPerson, 0.0001)
    }

    @Test fun splitInvalid() {
        assertNull(FinanceCalc.splitBill(100.0, 0))
        assertNull(FinanceCalc.splitBill(-1.0, 2))
    }

    @Test fun discount() {
        val d = FinanceCalc.applyDiscount(500.0, 30.0)!!
        assertEquals(350.0, d.finalPrice, 0.0001)
        assertEquals(150.0, d.saved, 0.0001)
    }

    @Test fun discountInvalid() {
        assertNull(FinanceCalc.applyDiscount(100.0, 120.0))
        assertNull(FinanceCalc.applyDiscount(-5.0, 10.0))
    }
}
