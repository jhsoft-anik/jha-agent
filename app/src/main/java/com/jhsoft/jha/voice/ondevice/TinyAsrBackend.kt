package com.jhsoft.jha.voice.ondevice

import android.os.Build
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * tinyasr 离线识别器的 JNI 入口([app/src/main/cpp/tinyasr_jni.cpp] 编出的
 * `libtinyasr_jni.so`,CI 里用 Rust 针对 aarch64-linux-android 现场构建后链接)。
 * 本地或没构建这个库的包里加载不到时 [loaded] 为 false,后端报不支持,不让上层崩。
 */
object TinyAsrNative {
    @Volatile var loaded: Boolean = false
        private set

    init {
        loaded = try {
            System.loadLibrary("tinyasr_jni")
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic external fun version(): Int
    @JvmStatic external fun load(modelPath: String, vadPath: String, threads: Int): Long
    @JvmStatic external fun transcribe(handle: Long, pcm: FloatArray, language: String): String?
    @JvmStatic external fun free(handle: Long)
}

/**
 * tinyasr(INT4 Zipformer,Rust 库 + C API)离线识别后端。模型文件是上游的 `.tzf.gz`,
 * 清单里按 gz 的大小和 SHA-256 校验下载,加载时才解压成 `.tzf` 再交给原生库
 * (见 [unpackedFile]);Silero VAD 同理。
 */
class TinyAsrBackend : OnDeviceSttBackend {
    override val id = ID

    override fun supports(family: String) = family == FAMILY

    override fun abiSupported() = ABI in Build.SUPPORTED_ABIS

    override fun load(pack: InstalledVoicePack, options: EngineOptions): OnDeviceSttEngine {
        if (!TinyAsrNative.loaded) {
            throw OnDeviceSttException(OnDeviceSttException.Kind.Unsupported, "tinyasr native library is not available in this build")
        }
        val model = unpackedFile(pack, "model")
        val vad = unpackedFile(pack, "vad")
        val handle = try {
            TinyAsrNative.load(model.absolutePath, vad.absolutePath, options.threads.coerceAtLeast(1))
        } catch (e: UnsatisfiedLinkError) {
            throw OnDeviceSttException(OnDeviceSttException.Kind.Unsupported, "tinyasr native library unavailable", e)
        } catch (e: Throwable) {
            throw OnDeviceSttException(OnDeviceSttException.Kind.Corrupt, "tinyasr load failed: ${e.message}", e)
        }
        if (handle == 0L) throw OnDeviceSttException(OnDeviceSttException.Kind.Corrupt, "tinyasr failed to load ${model.name}")
        return Engine(handle, pack.entry.languages)
    }

    /** 一个加载好的 tinyasr 模型。解码和释放互斥,和 sherpa 后端同一套约定。 */
    private class Engine(
        private val handle: Long,
        private val languages: List<String>,
    ) : OnDeviceSttEngine {
        private val lock = Any()
        private var closed = false

        override suspend fun transcribe(pcm: ShortArray, language: String?): String =
            withContext(Dispatchers.Default) { synchronized(lock) { decode(pcm, language) } }

        private fun decode(pcm: ShortArray, language: String?): String {
            if (closed) throw OnDeviceSttException(OnDeviceSttException.Kind.Missing, "recognizer released")
            if (!TinyAsrNative.loaded) {
                throw OnDeviceSttException(OnDeviceSttException.Kind.Unsupported, "tinyasr native library is not available in this build")
            }
            val json = try {
                TinyAsrNative.transcribe(handle, SherpaOnnxBackend.toFloat(pcm), pickLanguage(language, languages))
            } catch (e: UnsatisfiedLinkError) {
                throw OnDeviceSttException(OnDeviceSttException.Kind.Unsupported, "tinyasr native library unavailable", e)
            } catch (e: Throwable) {
                throw OnDeviceSttException(OnDeviceSttException.Kind.Failed, "tinyasr transcribe failed: ${e.message}", e)
            } ?: throw OnDeviceSttException(OnDeviceSttException.Kind.Failed, "tinyasr returned no result for this audio")
            return joinWords(json)
        }

        override fun close() = synchronized(lock) {
            if (!closed) {
                closed = true
                if (TinyAsrNative.loaded) runCatching { TinyAsrNative.free(handle) }
            }
        }
    }

    companion object {
        const val ID = "tinyasr"
        private const val FAMILY = "tinyasr"
        private const val ABI = "arm64-v8a"

        /** 清单文件是 `.gz` 时解压到同目录的去后缀文件(已有非空的就直接用);不是 gz 原样返回。 */
        internal fun unpackedFile(pack: InstalledVoicePack, role: String): File {
            val src = pack.file(role)
            if (!src.name.endsWith(".gz")) return src
            val out = File(src.parentFile, src.name.removeSuffix(".gz"))
            if (out.isFile && out.length() > 0) return out
            val tmp = File(src.parentFile, out.name + ".part")
            src.inputStream().use { input ->
                GZIPInputStream(input).use { gz -> tmp.outputStream().use { gz.copyTo(it) } }
            }
            if (!tmp.renameTo(out)) {
                tmp.delete()
                if (!out.isFile) throw OnDeviceSttException(OnDeviceSttException.Kind.Corrupt, "could not unpack ${src.name}")
            }
            return out
        }

        /**
         * 这次识别用哪个语言代码:调用方给的(精确匹配优先,其次同语种的第一个变体);
         * 没给或对不上就用模型列出的第一个。tinyasr 一次只认一个精确代码。
         */
        internal fun pickLanguage(language: String?, languages: List<String>): String {
            val candidates = languages.ifEmpty { listOf("en") }
            val want = language?.trim()?.lowercase()?.replace('_', '-')?.takeIf { it.isNotEmpty() } ?: return candidates.first()
            candidates.firstOrNull { it.lowercase().replace('_', '-') == want }?.let { return it }
            val base = want.substringBefore('-')
            candidates.firstOrNull { it.substringBefore('-').substringBefore('_').lowercase() == base }?.let { return it }
            return candidates.first()
        }

        /**
         * 原生库一次识别返回的 JSON 片段(每行一个词数组):按词拼字,
         * 带 `"join": true` 的显示词(接续词、标点)不加空格,其余隔空格。
         */
        internal fun joinWords(json: String): String {
            val out = StringBuilder()
            for (piece in json.lineSequence()) {
                val trimmed = piece.trim()
                if (trimmed.isEmpty()) continue
                val words = runCatching { Json.parseToJsonElement(trimmed).jsonArray }.getOrNull() ?: continue
                for (word in words) {
                    val obj = runCatching { word.jsonObject }.getOrNull() ?: continue
                    val text = obj["text"]?.jsonPrimitive?.content ?: continue
                    if (text.isEmpty()) continue
                    val join = obj["join"]?.jsonPrimitive?.booleanOrNull == true
                    if (out.isNotEmpty() && !join) out.append(' ')
                    out.append(text)
                }
            }
            return out.toString().trim()
        }
    }
}
