package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RandomPlayTest {

    @Test fun diceRollsInRange() {
        val rolls = RandomPlay.rollDice(3, 6, Random(42))
        assertEquals(3, rolls.size)
        assertTrue(rolls.all { it in 1..6 })
    }

    @Test fun diceClampsInsaneInput() {
        val rolls = RandomPlay.rollDice(999, 1, Random(1))
        assertEquals(20, rolls.size)           // count clamped to 20
        assertTrue(rolls.all { it in 1..2 })   // sides clamped to >= 2
    }

    @Test fun pickNumberIsInclusiveAndBounded() {
        repeat(50) { seed ->
            assertTrue(RandomPlay.pickNumber(1, 6, Random(seed.toLong())) in 1..6)
        }
    }

    @Test fun pickNumberHandlesReversedBounds() {
        assertTrue(RandomPlay.pickNumber(10, 1, Random(0)) in 1..10)
    }

    @Test fun chooseFromReturnsAnOptionOrNull() {
        val opts = listOf("a", "b", "c")
        assertTrue(RandomPlay.chooseFrom(opts, Random(5)) in opts)
        assertNull(RandomPlay.chooseFrom(listOf("  ", ""), Random(5)))
    }

    @Test fun coinIsDeterministicWithSameSeed() {
        assertEquals(RandomPlay.flipCoin(Random(7)), RandomPlay.flipCoin(Random(7)))
    }
}
