package com.jhsoft.jha.voiceprint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceprintStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    /** 假向量器:第一段 PCM 的第一个样本当名字,查表得向量。 */
    private fun fake(table: Map<Int, FloatArray>): (ShortArray) -> FloatArray =
        { pcm -> table[pcm.firstOrNull()?.toInt() ?: 0] ?: floatArrayOf(0f, 1f) }

    private fun pcm(marker: Int) = shortArrayOf(marker.toShort(), 1, 2, 3)

    private fun store(file: File, table: Map<Int, FloatArray>) = VoiceprintStore(file, fake(table))

    @Test fun cosineBasics() {
        assertEquals(1f, VoiceprintStore.cosine(floatArrayOf(1f, 0f), floatArrayOf(1f, 0f))!!, 0.0001f)
        assertEquals(0f, VoiceprintStore.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f))!!, 0.0001f)
        assertNull(VoiceprintStore.cosine(floatArrayOf(0f, 0f), floatArrayOf(1f, 0f)))
        assertNull(VoiceprintStore.cosine(FloatArray(0), floatArrayOf(1f)))
    }

    @Test fun enrollAveragesAndPersists() {
        val file = File(tmp.root, "voiceprint.json")
        val table = mapOf(1 to floatArrayOf(1f, 0f), 2 to floatArrayOf(0.6f, 0.8f))
        val store = store(file, table)
        val profile = store.enroll("Ami", listOf(pcm(1), pcm(2)))!!
        // 平均后归一化:方向应介于两个向量之间,模为 1。
        val restored = store(file, table).snapshot().profiles.single()
        assertEquals(profile.id, restored.id)
        assertEquals("Ami", restored.name)
        assertTrue(VoiceprintStore.cosine(restored.vector, floatArrayOf(0.8f, 0.4f))!! > 0.99f)
    }

    @Test fun acceptFollowsEnabledProfilesAndSensitivity() {
        val file = File(tmp.root, "voiceprint.json")
        val table = mapOf(
            1 to floatArrayOf(1f, 0f),        // 本人
            2 to floatArrayOf(0f, 1f),        // 别人(正交)
            3 to floatArrayOf(0.45f, 0.89f),  // 有点像(~0.45)
        )
        val store = store(file, table)
        // 没开/没登记不拦。
        assertTrue(store.accept(pcm(2)))
        store.enroll("Ami", listOf(pcm(1)))
        assertTrue(store.accept(pcm(2))) // 还没开
        store.setEnabled(true)
        assertTrue(store.accept(pcm(1)))
        assertFalse(store.accept(pcm(2)))
        // 中等相似:Chill 过、Strict 不过。
        store.setSensitivity(VoiceprintSensitivity.Chill)
        assertTrue(store.accept(pcm(3)))
        store.setSensitivity(VoiceprintSensitivity.Strict)
        assertFalse(store.accept(pcm(3)))
        assertTrue(store.accept(pcm(1)))
    }

    @Test fun removeDropsProfile() {
        val file = File(tmp.root, "voiceprint.json")
        val store = store(file, mapOf(1 to floatArrayOf(1f, 0f)))
        val profile = store.enroll("Baba", listOf(pcm(1)))!!
        store.remove(profile.id)
        assertTrue(store.snapshot().profiles.isEmpty())
        assertTrue(store.store2Empty(file))
    }

    private fun VoiceprintStore.store2Empty(file: File) =
        VoiceprintStore(file, fake(emptyMap())).snapshot().profiles.isEmpty()
}
