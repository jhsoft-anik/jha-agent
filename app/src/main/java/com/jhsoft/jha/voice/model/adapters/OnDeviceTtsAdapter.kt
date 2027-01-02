package com.jhsoft.jha.voice.model.adapters

import android.content.Context
import com.jhsoft.jha.core.model.TtsCapabilities
import com.jhsoft.jha.core.model.TtsError
import com.jhsoft.jha.core.model.TtsModel
import com.jhsoft.jha.core.model.TtsRequest
import com.jhsoft.jha.core.model.TtsResponse
import com.jhsoft.jha.voice.cascade.SentenceSplitter
import com.jhsoft.jha.voice.model.ResolvedVoiceModel
import com.jhsoft.jha.voice.model.TtsProtocol
import com.jhsoft.jha.voice.model.VoiceCapability
import com.jhsoft.jha.voice.model.VoiceModelError
import com.jhsoft.jha.voice.ondevice.EngineOptions
import com.jhsoft.jha.voice.ondevice.EspeakData
import com.jhsoft.jha.voice.ondevice.InstalledVoicePack
import com.jhsoft.jha.voice.ondevice.VoicePackCatalog
import com.jhsoft.jha.voice.ondevice.VoicePackEntry
import com.jhsoft.jha.voice.ondevice.VoicePackStore
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 本机离线合成(已下载的 Piper 语音包,sherpa-onnx OfflineTts)。整段文本切句后逐句合成拼成一段 WAV,
 * 非流式;模型加载一次留着,换包(删了重下、换版本)时按目录路径认,不对就释放重载。
 * 文件不在报 [VoiceModelError.PackMissing],其余失败报本机失败,都会由备援链换下一个。
 */
class OnDeviceTtsAdapter(
    private val catalog: () -> VoicePackCatalog,
    private val store: VoicePackStore,
) : TtsAdapter {
    override val protocol = TtsProtocol.OnDeviceTts

    override fun create(context: Context, model: ResolvedVoiceModel, capabilities: TtsCapabilities): TtsModel {
        val binding = model.ttsBinding(protocol)
        val entry = entry(binding.endpoint.ifBlank { model.model.id })
        val delegate = PiperTtsModel(context.applicationContext, entry, store, capabilities)
        return categorized(withDefaultVoice(delegate, binding.voice))
    }

    private fun entry(packId: String): VoicePackEntry {
        val packs = try {
            catalog()
        } catch (e: Exception) {
            throw VoiceModelError.OnDeviceFailed("Voice pack catalog is unavailable", e)
        }
        return packs.entry(packId) ?: throw VoiceModelError.PackMissing(packId)
    }
}

internal class PiperTtsModel(
    private val context: Context,
    private val entry: VoicePackEntry,
    private val store: VoicePackStore,
    capabilities: TtsCapabilities,
) : TtsModel {
    override val name: String = "on-device-tts/${entry.id}"

    override val capabilities: TtsCapabilities = TtsCapabilities(
        voices = entry.speakers.toSet().ifEmpty { null },
        maxChars = capabilities.maxChars,
        formats = setOf("wav"),
    )

    private val lock = Any()
    private var loaded: OfflineTts? = null
    private var loadedFrom: File? = null

    override suspend fun synthesize(request: TtsRequest): TtsResponse = withContext(Dispatchers.Default) {
        // 每次现查:文件后来才下好也能直接用,删掉了就报「需要下载」
        val pack = store.installedAny(entry) ?: throw VoiceModelError.PackMissing(entry.id)
        val chunks = chunkText(request.text)
        if (chunks.isEmpty()) throw TtsError.BadAudio("nothing to speak")
        val sid = speakerIndex(request.voice, entry.speakers)
        val speed = (request.speed ?: 1f).coerceIn(0.5f, 2f)
        val pcm = ByteArrayOutputStream()
        var sampleRate = 0
        synchronized(lock) {
            val tts = ttsLocked(pack)
            for (chunk in chunks) {
                val audio = try {
                    tts.generate(chunk, sid, speed)
                } catch (e: UnsatisfiedLinkError) {
                    throw VoiceModelError.Unsupported(VoiceCapability.TTS, TtsProtocol.OnDeviceTts.name)
                } catch (e: Exception) {
                    throw VoiceModelError.OnDeviceFailed("On-device synthesis failed: ${e.message}", e)
                }
                if (sampleRate == 0) sampleRate = audio.sampleRate
                appendPcm16Le(pcm, audio.samples)
            }
        }
        val bytes = wavBytes(pcm.toByteArray(), sampleRate)
        TtsResponse(bytes, "audio/wav", sampleRate.takeIf { it > 0 })
    }

    /** 已加载的合成器(按模型文件目录认);没加载或换了包就(重新)加载。调用方须持 [lock]。 */
    private fun ttsLocked(pack: InstalledVoicePack): OfflineTts {
        loaded?.takeIf { loadedFrom == pack.dir }?.let { return it }
        loaded?.release()
        loaded = null
        loadedFrom = null
        val model = try {
            pack.file("model")
        } catch (e: Exception) {
            throw VoiceModelError.OnDeviceFailed("On-device voice pack is incomplete: ${e.message}", e)
        }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = model.absolutePath,
                    lexicon = "",
                    tokens = "",
                    dataDir = EspeakData.ensure(context).absolutePath,
                    dictDir = "",
                    noiseScale = 0.5f,
                    noiseScaleW = 0.333f,
                    lengthScale = 1.0f,
                ),
                numThreads = EngineOptions.default().threads,
            ),
            ruleFsts = "",
            ruleFars = "",
            maxNumSentences = 1,
        )
        val tts = try {
            OfflineTts(null, config)
        } catch (e: UnsatisfiedLinkError) {
            throw VoiceModelError.Unsupported(VoiceCapability.TTS, TtsProtocol.OnDeviceTts.name)
        } catch (e: Throwable) {
            throw VoiceModelError.OnDeviceFailed("On-device voice failed to load: ${e.message}", e)
        }
        loaded = tts
        loadedFrom = pack.dir
        return tts
    }

    private fun appendPcm16Le(out: ByteArrayOutputStream, samples: FloatArray) {
        for (sample in samples) {
            val v = (sample.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort().toInt()
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }
    }

    private fun wavBytes(pcm: ByteArray, sampleRate: Int): ByteArray {
        val rate = sampleRate.takeIf { it > 0 } ?: 22050
        val out = ByteArrayOutputStream(44 + pcm.size)
        fun le32(v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF); out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
        }
        fun le16(v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
        }
        out.write("RIFF".toByteArray(Charsets.ISO_8859_1)); le32(36 + pcm.size); out.write("WAVE".toByteArray(Charsets.ISO_8859_1))
        out.write("fmt ".toByteArray(Charsets.ISO_8859_1)); le32(16); le16(1); le16(1); le32(rate)
        le32(rate * 2); le16(2); le16(16)
        out.write("data".toByteArray(Charsets.ISO_8859_1)); le32(pcm.size); out.write(pcm)
        return out.toByteArray()
    }

    companion object {
        /** 音色名到说话人编号:名单里找到用它的下标,没给或不认就用第一个。 */
        internal fun speakerIndex(voice: String?, speakers: List<String>): Int =
            speakers.indexOf(voice?.trim()).takeIf { it >= 0 } ?: 0

        /**
         * 切成能一次合成的小段:句号(含孟加拉语 দাঁড়ি)/问叹号/分号/换行处断句,短的合并到 [MAX_CHUNK] 以内,
         * 太长的按空格再切。标记装饰和多余空格由 [SentenceSplitter.clean] 去掉。
         */
        internal fun chunkText(text: String): List<String> {
            val out = mutableListOf<String>()
            val current = StringBuilder()
            fun flush() {
                val cleaned = SentenceSplitter.clean(current.toString())
                if (cleaned.isNotEmpty()) out += cleaned
                current.clear()
            }
            for (piece in text.split(PIECE)) {
                if (piece.isEmpty()) continue
                if (current.isNotEmpty() && current.length + piece.length > MAX_CHUNK) flush()
                current.append(piece)
                while (current.length > MAX_CHUNK) {
                    val cut = current.lastIndexOf(' ', MAX_CHUNK).takeIf { it > MAX_CHUNK / 2 } ?: MAX_CHUNK
                    out += SentenceSplitter.clean(current.substring(0, cut))
                    current.delete(0, cut)
                }
            }
            flush()
            return out.filter { it.isNotEmpty() }
        }

        private val PIECE = Regex("(?<=[।.!?;:])|(?<=\\n)")
        private const val MAX_CHUNK = 300
    }
}
