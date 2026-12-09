package com.jhsoft.jha.cap.sandbox

import android.content.Context
import com.jhsoft.jha.about.ApkIntegrity
import com.jhsoft.jha.core.net.NetProxy
import com.jhsoft.jha.download.DownloadFile
import com.jhsoft.jha.download.DownloadProgress
import com.jhsoft.jha.download.VerifiedDownload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * GitHub CLI(gh)按需下载:连上 GitHub 账号或打开 App 时发现沙箱里没有,就从官方 release
 * 下锁定版本的 tar.gz(大小+SHA-256 都验),解出 bin/gh 存本机,装进沙箱 rootfs 的 /usr/local/bin/gh。
 * 不再随 APK 打包(省 ~15MB);下不到也不挡沙箱,GH_TOKEN 还能给 git/curl 用。
 */
object GhInstaller {
    const val VERSION = "2.106.1"
    const val URL = "https://github.com/cli/cli/releases/download/v2.106.1/gh_2.106.1_linux_arm64.tar.gz"
    const val SHA256 = "b661012cb007e5bb27ddc95946c1a4280d266f93af0c99cae7623b7480b72024"
    const val SIZE = 13_813_233L
    private const val KEY = "gh-cli"

    @Volatile
    private var downloader: VerifiedDownload? = null

    private fun downloader(context: Context): VerifiedDownload = downloader ?: synchronized(this) {
        downloader ?: VerifiedDownload(
            NetProxy.shared.client(OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS)),
        ).also { downloader = it }
        downloader!!
    }

    fun directory(context: Context): File = File(context.applicationContext.filesDir, "tools/gh")

    fun binaryFile(context: Context): File = File(directory(context), "gh")

    fun installed(context: Context): Boolean = binaryFile(context).let { it.isFile && it.length() > 0 }

    fun progress(context: Context): StateFlow<DownloadProgress> = downloader(context).progress(KEY)

    /** 已经在下或已经装好就什么都不做;返回这次有没有新启动下载。 */
    fun ensureAsync(context: Context): Boolean {
        if (installed(context)) return false
        val app = context.applicationContext
        val dir = directory(app)
        val target = File(dir, "gh-$VERSION.tar.gz")
        val file = DownloadFile(
            target = target,
            sources = listOf(URL),
            verify = { f -> ApkIntegrity.verify(f, SIZE, "sha256:$SHA256") },
            size = SIZE,
        )
        return downloader(app).start(
            key = KEY,
            files = listOf(file),
            prepare = { dir.mkdirs() },
        ) {
            // 下完验过:解出 gh 放好,再让 rootfs 安装器把它补进沙箱(已装好的环境走快路径补文件)。
            withContext(Dispatchers.IO) {
                val bytes = extractGh(target) ?: return@withContext
                binaryFile(app).writeBytes(bytes)
                runCatching { RootfsInstaller.create(app).install { _, _ -> } }
            }
        }
    }

    /** 从 tar.gz 里取出 bin/gh 的字节(tar 头 512 字节一块,只认普通文件,大小设防)。 */
    internal fun extractGh(tarGz: File): ByteArray? = runCatching {
        GZIPInputStream(FileInputStream(tarGz).buffered()).use { input ->
            val header = ByteArray(512)
            while (true) {
                if (!readFully(input, header)) return@use null
                if (header.all { it == 0.toByte() }) continue
                val name = header.decodeName()
                val size = header.decodeSize()
                if (size < 0 || size > 128L * 1024 * 1024) return@use null
                val type = header[156].toInt().toChar()
                val data = ByteArray(size.toInt())
                if (size > 0 && !readFully(input, data)) return@use null
                val padding = ((512 - (size % 512)) % 512).toInt()
                if (padding > 0) {
                    val skip = ByteArray(padding)
                    if (!readFully(input, skip)) return@use null
                }
                if (type == '0' || type == '\u0000') {
                    if (name.endsWith("/bin/gh") || name == "bin/gh" || name.endsWith("bin/gh")) return@use data
                }
            }
        }
    }.getOrNull()

    private fun readFully(input: java.io.InputStream, buf: ByteArray): Boolean {
        var at = 0
        while (at < buf.size) {
            val read = input.read(buf, at, buf.size - at)
            if (read < 0) return false
            at += read
        }
        return true
    }

    private fun ByteArray.decodeName(): String {
        val prefix = decodeField(345, 155)
        val name = decodeField(0, 100)
        return if (prefix.isNotEmpty()) "$prefix/$name" else name
    }

    private fun ByteArray.decodeSize(): Long {
        val text = decodeField(124, 12).trim()
        return text.toLongOrNull(8) ?: -1L
    }

    private fun ByteArray.decodeField(offset: Int, length: Int): String =
        toString(offset, length, Charsets.UTF_8).trimEnd('\u0000', ' ')
}
