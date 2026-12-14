package com.niko.ai.intelligence.memory

import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRankerTest {

    private val now = 1_700_000_000_000L
    private fun day(n: Int) = now - n * 86_400_000L

    private fun mem(
        id: Long,
        title: String,
        content: String = "",
        category: MemoryCategory = MemoryCategory.NOTE,
        importance: Int = Memory.DEFAULT_IMPORTANCE,
        pinned: Boolean = false,
        updatedAt: Long = now,
    ) = Memory(
        id = id,
        category = category,
        title = title,
        content = content,
        pinned = pinned,
        importance = importance,
        updatedAt = updatedAt,
    )

    @Test
    fun titleHitRanksAboveContentHit() {
        val titleHit = mem(1, title = "Kahve tercihi", content = "x")
        val contentHit = mem(2, title = "İçecekler", content = "kahve severim")
        val result = MemoryRanker.rank("kahve", listOf(contentHit, titleHit), now = now)
        assertEquals(titleHit.id, result.first().id)
    }

    @Test
    fun nonMatchingAreFilteredOut() {
        val match = mem(1, title = "Kahve tercihi")
        val other = mem(2, title = "Spor salonu programı")
        val result = MemoryRanker.rank("kahve", listOf(match, other), now = now)
        assertEquals(1, result.size)
        assertEquals(match.id, result.first().id)
    }

    @Test
    fun emptyQueryFallsBackToImportanceThenRecency() {
        val low = mem(1, title = "a", importance = 1, updatedAt = now)
        val high = mem(2, title = "b", importance = 5, updatedAt = day(10))
        val pinned = mem(3, title = "c", pinned = true, updatedAt = day(20))
        val result = MemoryRanker.rank("", listOf(low, high, pinned), now = now)
        // pinned (effective 5) and high (5) outrank low; among equals, newer wins → high before pinned.
        assertEquals(high.id, result[0].id)
        assertEquals(pinned.id, result[1].id)
        assertEquals(low.id, result[2].id)
    }

    @Test
    fun recencyBreaksTiesForEqualOverlap() {
        val old = mem(1, title = "Kahve", updatedAt = day(10))
        val fresh = mem(2, title = "Kahve", updatedAt = now)
        val result = MemoryRanker.rank("kahve", listOf(old, fresh), now = now)
        assertEquals(fresh.id, result.first().id)
    }

    @Test
    fun limitIsRespected() {
        val candidates = (1..5L).map { mem(it, title = "kahve $it") }
        assertEquals(2, MemoryRanker.rank("kahve", candidates, limit = 2, now = now).size)
    }

    @Test
    fun categoryAndImportanceRaiseScore() {
        // Same single content hit, but a high-importance PROFILE should beat a default NOTE.
        val profile = mem(1, title = "x", content = "kahve", category = MemoryCategory.PROFILE, importance = 5)
        val note = mem(2, title = "y", content = "kahve", category = MemoryCategory.NOTE, importance = 3)
        val result = MemoryRanker.rank("kahve", listOf(note, profile), now = now)
        assertTrue(result.first().id == profile.id)
    }
}
