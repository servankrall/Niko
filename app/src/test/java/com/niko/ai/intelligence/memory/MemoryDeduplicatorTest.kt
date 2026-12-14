package com.niko.ai.intelligence.memory

import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryDeduplicatorTest {

    private fun mem(id: Long, title: String, content: String = "", category: MemoryCategory = MemoryCategory.NOTE) =
        Memory(id = id, category = category, title = title, content = content)

    @Test
    fun detectsNearDuplicateSameCategory() {
        val candidate = mem(0, "Kahveyi sütlü severim")
        val existing = mem(1, "Kahveyi sütlü severim ben")
        val dup = MemoryDeduplicator.findDuplicate(candidate, listOf(existing))
        assertEquals(existing.id, dup?.id)
    }

    @Test
    fun differentCategoryIsNotDuplicate() {
        val candidate = mem(0, "Kahveyi sütlü severim", category = MemoryCategory.NOTE)
        val existing = mem(1, "Kahveyi sütlü severim", category = MemoryCategory.PROFILE)
        assertNull(MemoryDeduplicator.findDuplicate(candidate, listOf(existing)))
    }

    @Test
    fun unrelatedIsNotDuplicate() {
        val candidate = mem(0, "Kahve tercihi")
        val existing = mem(1, "Spor salonu programı")
        assertNull(MemoryDeduplicator.findDuplicate(candidate, listOf(existing)))
    }

    @Test
    fun containmentSimilarityIsOne() {
        val a = setOf("ab", "cd")
        val b = setOf("ab", "cd", "ef", "gh")
        assertEquals(1.0, MemoryDeduplicator.similarity(a, b), 0.0001)
    }

    @Test
    fun jaccardSimilarityComputed() {
        val a = setOf("ab", "cd", "ef")
        val b = setOf("ab", "cd", "xy")
        // intersection 2, union 4 → 0.5
        assertEquals(0.5, MemoryDeduplicator.similarity(a, b), 0.0001)
    }

    @Test
    fun disjointSimilarityIsZero() {
        assertEquals(0.0, MemoryDeduplicator.similarity(setOf("ab"), setOf("cd")), 0.0001)
    }

    @Test
    fun picksMostSimilarAmongCandidates() {
        val candidate = mem(0, "Kahveyi sütlü severim")
        val weak = mem(1, "Kahve ve çay")
        val strong = mem(2, "Kahveyi sütlü severim ben")
        val dup = MemoryDeduplicator.findDuplicate(candidate, listOf(weak, strong))
        assertEquals(strong.id, dup?.id)
    }
}
