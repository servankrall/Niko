package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MotivationTest {

    @Test fun returnsAKnownLine() {
        assertTrue(Motivation.random(Random(1)) in Motivation.LINES)
    }

    @Test fun deterministicWithSameSeed() {
        assertEquals(Motivation.random(Random(3)), Motivation.random(Random(3)))
    }

    @Test fun allLinesNonBlank() {
        assertTrue(Motivation.LINES.isNotEmpty())
        assertTrue(Motivation.LINES.all { it.isNotBlank() })
    }
}
