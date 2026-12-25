package com.niko.ai.offline.tools

/**
 * Small everyday money helpers: splitting a bill (with optional tip) and applying a discount.
 * Pure and unit-tested; returns null for nonsensical input (zero people, negative price, a
 * percentage outside 0..100) so the caller can respond honestly.
 */
object FinanceCalc {

    data class Split(val perPerson: Double, val totalWithTip: Double)

    fun splitBill(total: Double, people: Int, tipPercent: Double = 0.0): Split? {
        if (people <= 0 || total < 0 || tipPercent < 0) return null
        val withTip = total * (1.0 + tipPercent / 100.0)
        return Split(withTip / people, withTip)
    }

    data class Discount(val finalPrice: Double, val saved: Double)

    fun applyDiscount(price: Double, percent: Double): Discount? {
        if (price < 0 || percent < 0 || percent > 100) return null
        val saved = price * percent / 100.0
        return Discount(price - saved, saved)
    }
}
