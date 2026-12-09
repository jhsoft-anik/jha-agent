package com.jhsoft.jha.voice

import com.jhsoft.jha.voiceprint.VoiceprintStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceprintGateSessionTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fakeSession(events: Flow<SpeechEvent>) = object : SpeechSession {
        override val events: Flow<SpeechEvent> = events
        override val live: Boolean = false
        override fun release() {}
        override fun cancel() {}
    }

    private fun store(enabled: Boolean): VoiceprintStore {
        val table = mapOf(1 to floatArrayOf(1f, 0f), 2 to floatArrayOf(0f, 1f))
        val store = VoiceprintStore(File(tmp.root, "vp-${System.nanoTime()}.json"), embedder = { pcm ->
            table[pcm.firstOrNull()?.toInt() ?: 0] ?: floatArrayOf(0f, 1f)
        })
        store.enroll("Ami", listOf(shortArrayOf(1, 1, 1)))
        if (enabled) store.setEnabled(true)
        return store
    }

    private fun audio(marker: Int) = ShortArray(16000).also { it[0] = marker.toShort() }

    @Test fun matchingVoicePassesAndPartialsFlow() = runTest {
        val session = VoiceprintGateSession(
            fakeSession(flowOf(SpeechEvent.Partial("he", "llo"), SpeechEvent.Final("hello"))),
            store(enabled = true),
            capture = { audio(1) },
        )
        val events = session.events.toList()
        assertEquals(listOf(SpeechEvent.Final("hello")), events.filter { it is SpeechEvent.Final })
    }

    @Test fun strangerVoiceIsRejectedAndPartialsSuppressed() = runTest {
        val session = VoiceprintGateSession(
            fakeSession(flowOf(SpeechEvent.Partial("he", "llo"), SpeechEvent.Final("hello"))),
            store(enabled = true),
            capture = { audio(2) },
        )
        val events = session.events.toList()
        assertTrue(events.none { it is SpeechEvent.Partial })
        assertEquals(SpeechEvent.Failed(SpeechFailure.VoiceNotRecognized), events.single { it is SpeechEvent.Failed })
    }

    @Test fun disabledGateIsTransparent() = runTest {
        val session = VoiceprintGateSession(
            fakeSession(flowOf(SpeechEvent.Partial("he", "llo"), SpeechEvent.Final("hello"))),
            store(enabled = false),
            capture = { audio(2) },
        )
        val events = session.events.toList()
        assertEquals(SpeechEvent.Partial("he", "llo"), events.first())
        assertEquals(SpeechEvent.Final("hello"), events.last())
    }

    @Test fun tooShortAudioPasses() = runTest {
        val session = VoiceprintGateSession(
            fakeSession(flowOf(SpeechEvent.Final("হ্যাঁ"))),
            store(enabled = true),
            capture = { shortArrayOf(2, 2, 2) },
        )
        assertEquals(SpeechEvent.Final("হ্যাঁ"), session.events.first())
    }
}
