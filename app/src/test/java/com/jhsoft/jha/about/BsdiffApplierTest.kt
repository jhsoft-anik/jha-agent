package com.jhsoft.jha.about

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class BsdiffApplierTest {

    private fun bz2(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        BZip2CompressorOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    private fun patch(ctrlTriples: List<LongArray>, diff: ByteArray, extra: ByteArray, newSize: Int): ByteArray {
        val ctrlRaw = ByteBuffer.allocate(24 * ctrlTriples.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            ctrlTriples.forEach { triple -> triple.forEach { putLong(it) } }
        }.array()
        // BSDIFF40 header lengths are the *compressed* block sizes.
        val ctrlC = bz2(ctrlRaw)
        val diffC = bz2(diff)
        val extraC = bz2(extra)
        val header = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
        header.put("BSDIFF40".toByteArray(Charsets.US_ASCII))
        header.putLong(ctrlC.size.toLong())
        header.putLong(diffC.size.toLong())
        header.putLong(newSize.toLong())
        return header.array() + ctrlC + diffC + extraC
    }

    @Test fun appliesCopyLiteralAndSeek() {
        // old: [1,2,3,4,5,6]; new: copy 4 with diffs [0,0,10,0] -> [1,2,13,4],
        // literal [99], seek +1 (skip old 5), copy [6] with diff [0] -> [1,2,13,4,99,6]
        val old = byteArrayOf(1, 2, 3, 4, 5, 6)
        val expected = byteArrayOf(1, 2, 13, 4, 99, 6)
        val patchBytes = patch(
            ctrlTriples = listOf(longArrayOf(4, 1, 1), longArrayOf(1, 0, 0)),
            diff = byteArrayOf(0, 0, 10, 0, 0),
            extra = byteArrayOf(99),
            newSize = expected.size,
        )
        val dir = Files.createTempDirectory("bsdiff-test").toFile()
        val oldFile = File(dir, "old.bin").apply { writeBytes(old) }
        val patchFile = File(dir, "patch.bsdiff").apply { writeBytes(patchBytes) }
        val outFile = File(dir, "out.bin")
        BsdiffApplier.apply(oldFile, patchFile, outFile)
        assertArrayEquals(expected, outFile.readBytes())
    }

    @Test fun rejectsGarbagePatch() {
        val dir = Files.createTempDirectory("bsdiff-test2").toFile()
        val oldFile = File(dir, "old.bin").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val patchFile = File(dir, "patch.bsdiff").apply { writeBytes("not a patch".toByteArray()) }
        val outFile = File(dir, "out.bin")
        assertThrows(IllegalArgumentException::class.java) {
            BsdiffApplier.apply(oldFile, patchFile, outFile)
        }
    }
}
