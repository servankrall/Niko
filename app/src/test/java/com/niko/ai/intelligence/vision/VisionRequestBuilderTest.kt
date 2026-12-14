package com.niko.ai.intelligence.vision

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionRequestBuilderTest {

    @Test
    fun dataUrlFormat() {
        assertEquals("data:image/jpeg;base64,QUJD", VisionRequestBuilder.dataUrl("image/jpeg", "QUJD"))
    }

    @Test
    fun buildsMultimodalUserMessage() {
        val obj = VisionRequestBuilder.build(
            model = "gpt-4o-mini",
            prompt = "Bu ne?",
            mimeType = "image/png",
            base64 = "QUJD",
        )
        assertEquals("gpt-4o-mini", obj["model"]!!.jsonPrimitive.content)
        assertEquals("false", obj["stream"]!!.jsonPrimitive.content)

        val message = obj["messages"]!!.jsonArray[0].jsonObject
        assertEquals("user", message["role"]!!.jsonPrimitive.content)

        val content = message["content"]!!.jsonArray
        val textPart = content[0].jsonObject
        assertEquals("text", textPart["type"]!!.jsonPrimitive.content)
        assertEquals("Bu ne?", textPart["text"]!!.jsonPrimitive.content)

        val imagePart = content[1].jsonObject
        assertEquals("image_url", imagePart["type"]!!.jsonPrimitive.content)
        assertEquals(
            "data:image/png;base64,QUJD",
            imagePart["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun blankPromptUsesDefault() {
        val obj = VisionRequestBuilder.build("m", "   ", "image/jpeg", "QUJD")
        val text = obj["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonArray[0]
            .jsonObject["text"]!!.jsonPrimitive.content
        assertEquals(VisionRequestBuilder.DEFAULT_PROMPT, text)
    }

    @Test
    fun imageUrlIsPresentInSerializedForm() {
        val raw = VisionRequestBuilder.build("m", "p", "image/jpeg", "QUJD").toString()
        assertTrue(raw.contains("image_url"))
        assertTrue(raw.contains("data:image/jpeg;base64,QUJD"))
    }
}
