package com.jhsoft.jha.voice.ondevice

import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 只测纯 Kotlin 那几段(语言挑选、JSON 拼字、gz 解压),不加载原生库。 */
class TinyAsrBackendTest {

    private val catalog = VoicePackCatalog.parse(
        File("src/main/assets/voice-models/catalog.json").readText(),
    ) { backend, family -> OnDeviceBackends().supports(backend, family) }

    @Test
    fun backendClaimsOnlyTinyasrFamily() {
        val backend = TinyAsrBackend()
        assertEquals(TinyAsrBackend.ID, backend.id)
        assertTrue(backend.supports("tinyasr"))
        assertFalse(backend.supports("sense_voice"))
        assertFalse(backend.supports("whisper"))
    }

    @Test
    fun bundledTinyasrPacksAreListedWithModelAndVad() {
        for (id in listOf("tinyasr-bn", "tinyasr-en")) {
            val pack = catalog.entry(id)!!
            assertEquals(id, TinyAsrBackend.ID, pack.backend)
            assertEquals(id, "tinyasr", pack.family)
            val roles = pack.files.map { it.role }
            assertTrue("$id roles: $roles", "model" in roles && "vad" in roles)
            assertTrue("$id model is gzipped", pack.files.first { it.role == "model" }.name.endsWith(".gz"))
        }
        assertEquals(listOf("bn"), catalog.entry("tinyasr-bn")!!.languages)
    }

    @Test
    fun pickLanguageFallsBackAndMatchesBase() {
        val langs = listOf("en", "ru", "uk")
        assertEquals("en", TinyAsrBackend.pickLanguage(null, langs))
        assertEquals("en", TinyAsrBackend.pickLanguage("", langs))
        assertEquals("ru", TinyAsrBackend.pickLanguage("RU", langs))
        assertEquals("en", TinyAsrBackend.pickLanguage("en-US", langs))
        assertEquals("bn", TinyAsrBackend.pickLanguage("bn-BD", listOf("bn")))
        assertEquals("en", TinyAsrBackend.pickLanguage("fr", langs))
    }

    @Test
    fun joinWordsSpacesAndJoinedPieces() {
        val one = """[{"text":"Hello","start":0.0,"end":0.5},{"text":"world","start":0.5,"end":1.0}]"""
        assertEquals("Hello world", TinyAsrBackend.joinWords(one))
        val joined = """[{"text":"hel"},{"text":"lo","join":true},{"text":"!","join":true}]"""
        assertEquals("hello!", TinyAsrBackend.joinWords(joined))
        assertEquals("a world b", TinyAsrBackend.joinWords(one.replace("Hello", "a") + "\n" + """[{"text":"b"}]"""))
        assertEquals("", TinyAsrBackend.joinWords(""))
        assertEquals("", TinyAsrBackend.joinWords("[]"))
    }

    @Test
    fun unpacksGzipModelFileByRole() {
        val dir = Files.createTempDirectory("tinyasr-test").toFile()
        val entry = VoicePackEntry(
            id = "tinyasr-bn", version = 1, backend = "tinyasr", family = "tinyasr",
            displayName = "TinyASR Bengali", languages = listOf("bn"), recommendedFor = listOf("bn"),
            files = listOf(
                VoicePackFile("bn.tzf.gz", "model", 0, "0".repeat(64)),
                VoicePackFile("silero_vad.onnx.gz", "vad", 0, "0".repeat(64)),
            ),
            license = VoicePackLicense("Apache-2.0", "LICENSE", "test"),
            upstream = "https://example.invalid/",
        )
        val pack = InstalledVoicePack(entry, dir)
        val payload = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        File(dir, "bn.tzf.gz").outputStream().use { raw ->
            GZIPOutputStream(raw).use { it.write(payload) }
        }
        val out = TinyAsrBackend.unpackedFile(pack, "model")
        assertEquals("bn.tzf", out.name)
        assertTrue(out.readBytes().contentEquals(payload))
        // 已经解压好就不再重复解压。
        assertEquals(out.absolutePath, TinyAsrBackend.unpackedFile(pack, "model").absolutePath)
        // 不是 gz 的文件名原样返回。
        File(dir, "plain.tzf").writeBytes(payload)
        val plain = InstalledVoicePack(
            entry.copy(files = listOf(VoicePackFile("plain.tzf", "model", 0, "0".repeat(64)))),
            dir,
        )
        assertEquals("plain.tzf", TinyAsrBackend.unpackedFile(plain, "model").name)
    }
}
