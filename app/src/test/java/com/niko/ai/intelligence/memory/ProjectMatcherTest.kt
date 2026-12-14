package com.niko.ai.intelligence.memory

import com.niko.ai.domain.model.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectMatcherTest {

    private fun project(id: Long, name: String) = Project(id = id, name = name)

    @Test
    fun nameContainedInPhraseMatches() {
        val niko = project(1, "Niko")
        val garden = project(2, "Bahçe düzeni")
        val match = ProjectMatcher.bestMatch("niko projesine devam edelim", listOf(garden, niko))
        assertEquals(niko.id, match?.id)
    }

    @Test
    fun fuzzyPrefixMatches() {
        // "bisikletime" shares an 8-char prefix with the project's "bisiklet".
        val bike = project(1, "Bisiklet turu")
        val match = ProjectMatcher.bestMatch("bisikletime bakalım", listOf(bike))
        assertEquals(bike.id, match?.id)
    }

    @Test
    fun noReasonableMatchReturnsNull() {
        val book = project(1, "Kitap kulübü")
        assertNull(ProjectMatcher.bestMatch("hava durumu nasıl", listOf(book)))
    }

    @Test
    fun emptyProjectListReturnsNull() {
        assertNull(ProjectMatcher.bestMatch("herhangi bir şey", emptyList()))
    }

    @Test
    fun blankQueryReturnsNull() {
        assertNull(ProjectMatcher.bestMatch("   ", listOf(project(1, "Niko"))))
    }

    @Test
    fun picksBestScoringProject() {
        val a = project(1, "Mobil uygulama")
        val b = project(2, "Bahçe düzeni")
        // Query clearly leans toward project A via a shared long prefix on "uygulama".
        val match = ProjectMatcher.bestMatch("uygulamayı ilerletelim", listOf(a, b))
        assertEquals(a.id, match?.id)
    }
}
