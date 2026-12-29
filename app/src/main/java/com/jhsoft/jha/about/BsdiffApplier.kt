package com.jhsoft.jha.about

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * BSDIFF40 patch applier: patches are produced in CI by the classic `bsdiff`
 * tool between the previous release APK and the new one, so an update only
 * downloads the changed bytes instead of the whole APK. The old file is read
 * through a RandomAccessFile, so a full APK never sits in memory at once.
 */
internal object BsdiffApplier {

    fun apply(oldFile: File, patchFile: File, outFile: File) {
        val patch = patchFile.readBytes()
        require(patch.size >= 32) { "patch too small" }
        val header = ByteBuffer.wrap(patch, 0, 32).order(ByteOrder.LITTLE_ENDIAN)
        val magic = ByteArray(8).also { header.get(it) }
        require(magic.contentEquals(MAGIC)) { "not a BSDIFF40 patch" }
        val ctrlLen = header.long
        val diffLen = header.long
        val newSize = header.long
        require(ctrlLen >= 0 && diffLen >= 0 && newSize >= 0) { "bad patch header" }
        require(32 + ctrlLen + diffLen <= patch.size) { "patch truncated" }

        val ctrl = bzip2Slice(patch, 32, ctrlLen.toInt())
        val diff = bzip2Slice(patch, 32 + ctrlLen.toInt(), diffLen.toInt())
        val extraStart = 32 + ctrlLen.toInt() + diffLen.toInt()
        val extra = bzip2Slice(patch, extraStart, patch.size - extraStart)

        val oldSize = oldFile.length()
        val diffBuf = ByteArray(64 * 1024)
        val oldBuf = ByteArray(64 * 1024)
        RandomAccessFile(oldFile, "r").use { old ->
            outFile.outputStream().buffered().use { out ->
                var oldPos = 0L
                var newPos = 0L
                while (newPos < newSize) {
                    val x = readLongOrNull(ctrl) ?: break
                    val y = readLongOrNull(ctrl) ?: throw IOException("patch ctrl truncated")
                    val z = readLongOrNull(ctrl) ?: throw IOException("patch ctrl truncated")
                    require(x >= 0 && y >= 0) { "negative ctrl length" }

                    var remain = x
                    while (remain > 0) {
                        val n = minOf(remain, diffBuf.size.toLong()).toInt()
                        readFully(diff, diffBuf, n)
                        val avail = when {
                            oldPos >= oldSize -> 0
                            oldPos + n <= oldSize -> n
                            else -> (oldSize - oldPos).toInt()
                        }
                        if (avail > 0) {
                            old.seek(oldPos)
                            old.readFully(oldBuf, 0, avail)
                        }
                        for (i in 0 until n) {
                            val oldByte = if (i < avail) oldBuf[i].toInt() else 0
                            out.write(diffBuf[i].toInt() + oldByte)
                        }
                        oldPos += n
                        newPos += n
                        remain -= n
                    }

                    remain = y
                    while (remain > 0) {
                        val n = minOf(remain, diffBuf.size.toLong()).toInt()
                        readFully(extra, diffBuf, n)
                        out.write(diffBuf, 0, n)
                        newPos += n
                        remain -= n
                    }

                    oldPos += z
                }
                out.flush()
            }
        }
        if (outFile.length() != newSize) {
            outFile.delete()
            throw IOException("patched size mismatch: ${outFile.length()} != $newSize")
        }
    }

    private val MAGIC = "BSDIFF40".toByteArray(Charsets.US_ASCII)

    private fun bzip2Slice(patch: ByteArray, offset: Int, length: Int): InputStream =
        BZip2CompressorInputStream(ByteArrayInputStream(patch, offset, length)).buffered()

    private fun readLongOrNull(input: InputStream): Long? {
        val bytes = ByteArray(8)
        var read = 0
        while (read < 8) {
            val n = input.read(bytes, read, 8 - read)
            if (n < 0) return null
            read += n
        }
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).long
    }

    private fun readFully(input: InputStream, buf: ByteArray, n: Int) {
        var read = 0
        while (read < n) {
            val r = input.read(buf, read, n - read)
            if (r < 0) throw IOException("patch block truncated")
            read += r
        }
    }
}
