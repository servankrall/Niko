package com.niko.ai.offline.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PasswordGeneratorTest {

    @Test fun lengthIsClampedAndHonored() {
        assertEquals(16, PasswordGenerator.generate(16, true, Random(1)).length)
        assertEquals(6, PasswordGenerator.generate(2, true, Random(1)).length)    // min 6
        assertEquals(64, PasswordGenerator.generate(999, true, Random(1)).length) // max 64
    }

    @Test fun deterministicWithSameSeed() {
        assertEquals(
            PasswordGenerator.generate(20, true, Random(9)),
            PasswordGenerator.generate(20, true, Random(9)),
        )
    }

    @Test fun hasLowerUpperAndDigit() {
        val pw = PasswordGenerator.generate(16, true, Random(123))
        assertTrue(pw.any { it.isLowerCase() })
        assertTrue(pw.any { it.isUpperCase() })
        assertTrue(pw.any { it.isDigit() })
    }

    @Test fun noSymbolsWhenDisabled() {
        val pw = PasswordGenerator.generate(30, false, Random(3))
        assertTrue(pw.all { it.isLetterOrDigit() })
    }
}
