package com.niko.ai.intelligence.vision

import com.niko.ai.domain.vision.VisionImage
import com.niko.ai.domain.vision.VisionResult
import com.niko.ai.domain.vision.VisionSource
import com.niko.ai.domain.vision.VisionUnavailable
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionAnalyzerTest {

    private val image = VisionImage(ByteArray(3), "image/jpeg")

    private fun analyzer(
        online: suspend (VisionImage, String) -> String = { _, _ -> "" },
        ocr: suspend (VisionImage) -> String = { "" },
    ) = VisionAnalyzer(online, ocr)

    @Test
    fun nullImageIsNoImage() = runTest {
        val result = analyzer().analyze(null, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        assertEquals(VisionUnavailable.NO_IMAGE, (result as VisionResult.Unavailable).reason)
    }

    @Test
    fun onlineSuccessUsesAi() = runTest {
        val result = analyzer(online = { _, _ -> "Bir kedi fotoğrafı." })
            .analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        result as VisionResult.Success
        assertEquals(VisionSource.ONLINE_AI, result.source)
        assertEquals("Bir kedi fotoğrafı.", result.text)
    }

    @Test
    fun onlineBlankFallsBackToOcr() = runTest {
        val result = analyzer(online = { _, _ -> "" }, ocr = { "OCR metni" })
            .analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        result as VisionResult.Success
        assertEquals(VisionSource.LOCAL_OCR, result.source)
        assertEquals("OCR metni", result.text)
    }

    @Test
    fun onlineThrowsFallsBackToOcr() = runTest {
        val result = analyzer(online = { _, _ -> throw RuntimeException("network") }, ocr = { "OCR metni" })
            .analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        result as VisionResult.Success
        assertEquals(VisionSource.LOCAL_OCR, result.source)
    }

    @Test
    fun offlineOnlySkipsOnlineAndUsesOcr() = runTest {
        var onlineCalled = false
        val result = analyzer(
            online = { _, _ -> onlineCalled = true; "should not be used" },
            ocr = { "OCR metni" },
        ).analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = true)
        result as VisionResult.Success
        assertEquals(VisionSource.LOCAL_OCR, result.source)
        assertFalse(onlineCalled)
    }

    @Test
    fun offlineNoTextReportsOffline() = runTest {
        val result = analyzer(ocr = { "" })
            .analyze(image, "", isOnline = false, providerConfigured = true, offlineOnly = false)
        assertEquals(VisionUnavailable.OFFLINE, (result as VisionResult.Unavailable).reason)
    }

    @Test
    fun onlineNotConfiguredNoTextReportsNotConfigured() = runTest {
        val result = analyzer(ocr = { "" })
            .analyze(image, "", isOnline = true, providerConfigured = false, offlineOnly = false)
        assertEquals(VisionUnavailable.ONLINE_NOT_CONFIGURED, (result as VisionResult.Unavailable).reason)
    }

    @Test
    fun onlineConfiguredButNothingFoundReportsNoText() = runTest {
        val result = analyzer(online = { _, _ -> "" }, ocr = { "" })
            .analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        assertEquals(VisionUnavailable.NO_TEXT_FOUND, (result as VisionResult.Unavailable).reason)
    }

    @Test
    fun resultTextIsTrimmed() = runTest {
        val result = analyzer(online = { _, _ -> "  kenar boşluklu  " })
            .analyze(image, "", isOnline = true, providerConfigured = true, offlineOnly = false)
        assertTrue((result as VisionResult.Success).text == "kenar boşluklu")
    }
}
