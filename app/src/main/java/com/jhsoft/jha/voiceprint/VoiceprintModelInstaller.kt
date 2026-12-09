package com.jhsoft.jha.voiceprint

import android.content.Context
import com.jhsoft.jha.about.ApkIntegrity
import com.jhsoft.jha.core.net.NetProxy
import com.jhsoft.jha.download.DownloadFile
import com.jhsoft.jha.download.DownloadProgress
import com.jhsoft.jha.download.VerifiedDownload
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 声纹模型按需下载:CAM++ fp16(Apache-2.0,3D-Speaker)从 HuggingFace 锁定提交下到本机,
 * 大小与 SHA-256 都过 [ApkIntegrity.verify] 才生效;下好后 [SpeakerEmbedder] 直接读这个文件。
 * 不随 APK 打包(省 ~13MB)。
 */
object VoiceprintModelInstaller {
    const val URL =
        "https://huggingface.co/Luigi/campplus-zh-en-onnx/resolve/aa79cf9b8628a46ca362bf9bf7cde226a470a282/campplus_zh_en_fp16.onnx"
    /** 镜像源:主站连不上时自动换它(同样锁定提交,校验不变)。 */
    const val MIRROR_URL =
        "https://hf-mirror.com/Luigi/campplus-zh-en-onnx/resolve/aa79cf9b8628a46ca362bf9bf7cde226a470a282/campplus_zh_en_fp16.onnx"
    const val SHA256 = "62eb2d79d363c1fd5ee093a4b0dcb5470d5ad3b7452612b67cce9b89f36c8ef3"
    const val SIZE = 14_695_579L
    private const val KEY = "voiceprint-model"

    @Volatile
    private var downloader: VerifiedDownload? = null

    private fun downloader(context: Context): VerifiedDownload = downloader ?: synchronized(this) {
        downloader ?: VerifiedDownload(
            NetProxy.shared.client(OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS)),
        ).also { downloader = it }
        downloader!!
    }

    fun progress(context: Context): StateFlow<DownloadProgress> = downloader(context).progress(KEY)

    /** 已经装好或已经在下就跳过;返回这次有没有新启动。 */
    fun ensureAsync(context: Context): Boolean {
        if (SpeakerEmbedder.isInstalled(context)) return false
        val app = context.applicationContext
        val target = SpeakerEmbedder.modelFile(app)
        val file = DownloadFile(
            target = target,
            sources = listOf(URL, MIRROR_URL),
            verify = { f -> ApkIntegrity.verify(f, SIZE, "sha256:$SHA256") },
            size = SIZE,
        )
        return downloader(app).start(
            key = KEY,
            files = listOf(file),
            prepare = { target.parentFile?.mkdirs() },
        )
    }
}
