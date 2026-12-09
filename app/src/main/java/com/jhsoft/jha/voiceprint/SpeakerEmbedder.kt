package com.jhsoft.jha.voiceprint

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import java.io.File

/**
 * 声纹向量:CAM++ 把 16kHz 单声道 PCM 算成一个向量(192 维)。模型不随包,第一次用时由
 * [VoiceprintModelInstaller] 下好放在本机文件里;没下好之前抛 [IllegalStateException],
 * 上层按「先下载」处理(验证时放行,不把主人锁在门外)。
 * 原生对象只建一次、串行使用(调用都在锁里)。
 */
class SpeakerEmbedder(context: Context) {
    private val lock = Any()
    private var extractor: SpeakerEmbeddingExtractor? = null
    private val app = context.applicationContext

    fun embed(pcm: ShortArray): FloatArray {
        if (pcm.isEmpty()) throw IllegalArgumentException("empty audio")
        val model = modelFile(app)
        if (!model.isFile) throw IllegalStateException("voiceprint model not downloaded")
        synchronized(lock) {
            val ext = extractor ?: SpeakerEmbeddingExtractor(
                config = SpeakerEmbeddingExtractorConfig(model = model.absolutePath, numThreads = 2),
            ).also { extractor = it }
            val stream = ext.createStream()
            try {
                stream.acceptWaveform(FloatArray(pcm.size) { pcm[it] / 32768f }, SAMPLE_RATE)
                return ext.compute(stream)
            } finally {
                stream.release()
            }
        }
    }

    companion object {
        const val MODEL_NAME = "campplus_zh_en_fp16.onnx"
        const val SAMPLE_RATE = 16000

        fun modelFile(context: Context): File =
            File(File(context.applicationContext.filesDir, "voiceprint"), MODEL_NAME)

        fun isInstalled(context: Context): Boolean = modelFile(context).let { it.isFile && it.length() > 0 }
    }
}
