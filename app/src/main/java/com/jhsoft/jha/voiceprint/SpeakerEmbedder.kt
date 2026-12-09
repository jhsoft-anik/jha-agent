package com.jhsoft.jha.voiceprint

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig

/**
 * 声纹向量:CAM++(随包 assets/voiceprint/,fp16,192 维)把 16kHz 单声道 PCM 算成一个向量。
 * 原生对象只建一次、串行使用(调用都在锁里);建不起来(模型损坏等)抛错,上层按验证失败处理并提示。
 */
class SpeakerEmbedder(context: Context) {
    private val lock = Any()
    private var extractor: SpeakerEmbeddingExtractor? = null
    private val assets = context.applicationContext.assets

    fun embed(pcm: ShortArray): FloatArray {
        if (pcm.isEmpty()) throw IllegalArgumentException("empty audio")
        synchronized(lock) {
            val ext = extractor ?: SpeakerEmbeddingExtractor(
                assetManager = assets,
                config = SpeakerEmbeddingExtractorConfig(model = MODEL, numThreads = 2),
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
        const val MODEL = "voiceprint/campplus_zh_en_fp16.onnx"
        const val SAMPLE_RATE = 16000
    }
}
