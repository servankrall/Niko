package com.niko.ai.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppMatcherTest {

    private val apps = listOf(
        InstalledApp("Trendyol", "com.trendyol"),
        InstalledApp("Ziraat Bankası", "com.ziraat.ziraatmobil"),
        InstalledApp("WhatsApp", "com.whatsapp"),
        InstalledApp("Hava Durumu", "com.weather"),
        InstalledApp("İnstagram", "com.instagram.android"),
    )

    @Test
    fun exactLabelMatch() {
        assertEquals("com.trendyol", AppMatcher.bestMatch("trendyol", apps)?.packageName)
    }

    @Test
    fun turkishCaseFoldingMatches() {
        // "İnstagram" folds to "instagram"; a plain "instagram" query must still resolve it.
        assertEquals("com.instagram.android", AppMatcher.bestMatch("instagram", apps)?.packageName)
    }

    @Test
    fun inflectedNameMatchesViaPrefix() {
        // "Trendyol'u aç" -> spoken name "Trendyol'u"; the label is a prefix of it.
        assertEquals("com.trendyol", AppMatcher.bestMatch("Trendyol'u", apps)?.packageName)
    }

    @Test
    fun partialWordMatchesByContains() {
        assertEquals("com.ziraat.ziraatmobil", AppMatcher.bestMatch("banka", apps)?.packageName)
    }

    @Test
    fun unknownNameReturnsNull() {
        assertNull(AppMatcher.bestMatch("getir", apps))
        assertNull(AppMatcher.bestMatch("spotify", apps))
    }

    @Test
    fun tooShortOrEmptyReturnsNull() {
        assertNull(AppMatcher.bestMatch("", apps))
        assertNull(AppMatcher.bestMatch("a", apps))
        assertNull(AppMatcher.bestMatch("trendyol", emptyList()))
    }

    @Test
    fun weakTokenOverlapAloneDoesNotMatch() {
        // "spor haberleri" shares no token with any label -> no false positive.
        assertNull(AppMatcher.bestMatch("spor haberleri", apps))
    }
}
