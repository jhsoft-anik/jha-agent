package com.jhsoft.jha.voice.ondevice

import android.content.Context
import java.io.File
import java.util.zip.ZipInputStream

/**
 * sherpa-onnx 的 Piper 合成要一份 eSpeak NG 数据目录(bn/en 音素化),AAR 里不带,
 * 所以裁一份(bn+en 两门语言的 lang/voices 加顶层音素表)打成 zip 随 APK 发,
 * 第一次合成时解压到 filesDir。解压按条目名校验不越出目标目录。
 */
object EspeakData {
    const val ASSET = "espeak-ng-data.zip"
    private const val DIR = "espeak-ng-data"
    private const val MARKER = "phondata"

    @Synchronized
    fun ensure(context: Context): File {
        val dir = File(context.filesDir, DIR)
        if (File(dir, MARKER).isFile) return dir
        dir.mkdirs()
        val root = dir.canonicalPath
        context.assets.open(ASSET).use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val out = File(dir, entry.name)
                    require(out.canonicalPath.startsWith(root)) { "bad zip entry ${entry.name}" }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zip.copyTo(it) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return dir
    }
}
