package com.jhsoft.jha.voice.model.adapters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 只测切句和音色编号挑选(纯 Kotlin,不加载 sherpa)。 */
class OnDeviceTtsAdapterTest {

    @Test
    fun speakerIndexPicksKnownVoiceElseFirst() {
        val speakers = listOf("00737", "01232", "rm")
        assertEquals(0, PiperTtsModel.speakerIndex(null, speakers))
        assertEquals(0, PiperTtsModel.speakerIndex("", speakers))
        assertEquals(1, PiperTtsModel.speakerIndex("01232", speakers))
        assertEquals(2, PiperTtsModel.speakerIndex(" rm ", speakers))
        assertEquals(0, PiperTtsModel.speakerIndex("nobody", speakers))
        assertEquals(0, PiperTtsModel.speakerIndex("00737", emptyList()))
    }

    @Test
    fun chunkTextSplitsAtBengaliAndLatinSentenceMarks() {
        val chunks = PiperTtsModel.chunkText("তুমি কেমন আছো। আমি ভালো আছি! ধন্যবাদ।")
        assertEquals(listOf("তুমি কেমন আছো। আমি ভালো আছি! ধন্যবাদ।"), chunks)
        val latin = PiperTtsModel.chunkText("Hello world. How are you? Fine; thanks")
        assertTrue(latin.all { it.isNotBlank() })
        assertEquals("Hello world. How are you? Fine; thanks", latin.joinToString(" "))
    }

    @Test
    fun chunkTextCleansMarkupAndCapsLength() {
        assertEquals(listOf("bold move"), PiperTtsModel.chunkText("**bold**  move"))
        assertEquals(emptyList<String>(), PiperTtsModel.chunkText("   "))
        assertEquals(emptyList<String>(), PiperTtsModel.chunkText("**"))
        val long = "word ".repeat(200).trim()
        val chunks = PiperTtsModel.chunkText(long)
        assertTrue("chunks: ${chunks.map { it.length }}", chunks.all { it.length <= 300 })
        assertEquals(long, chunks.joinToString(" "))
    }
}
