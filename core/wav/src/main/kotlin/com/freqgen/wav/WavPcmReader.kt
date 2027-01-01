package com.freqgen.wav

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun readHeader(input: RandomAccessFile, unfinished: Boolean = false): Pair<Int, Long> {
    val header = ByteArray(44)
    input.readFully(header)
    val values = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
    val rate = values.getInt(24)
    val dataSize = values.getInt(40).toLong() and 0xffff_ffffL
    if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF" ||
        String(header, 8, 8, Charsets.US_ASCII) != "WAVEfmt " ||
        String(header, 36, 4, Charsets.US_ASCII) != "data" ||
        values.getInt(16) != 16 || values.getShort(20).toInt() != 1 ||
        values.getShort(22).toInt() != 1 || values.getShort(34).toInt() != 16 ||
        rate !in listOf(44100, 48000) || (!unfinished &&
        (dataSize < 2 || dataSize % 2 != 0L || dataSize > input.length() - header.size))
    ) {
        throw IOException("无法分析此 WAV 文件")
    }
    return rate to dataSize / 2
}

/** Random access to WaveLab mono PCM16 files. The cursor is the exclusive end. */
class WavPcmReader(file: File) : Closeable {
    private val input = RandomAccessFile(file, "r")
    private val header = try {
        readHeader(input)
    } catch (failure: IOException) {
        input.close()
        throw failure
    }
    val sampleRate = header.first
    val sampleCount = header.second
    private var bytes = ByteBuffer.allocate(0)

    /** Reads up to [count] samples starting at [startSample]; no zero padding. */
    fun readRange(startSample: Long, dest: ShortArray, destOffset: Int = 0, count: Int): Int {
        require(destOffset >= 0 && count >= 0 && destOffset + count <= dest.size)
        val start = startSample.coerceIn(0L, sampleCount)
        val n = minOf(count.toLong(), sampleCount - start).toInt()
        if (n == 0) return 0
        val bytesNeeded = n * 2
        if (bytes.capacity() < bytesNeeded) {
            bytes = ByteBuffer.allocate(bytesNeeded).order(ByteOrder.LITTLE_ENDIAN)
        }
        input.seek(44 + start * 2)
        input.readFully(bytes.array(), 0, bytesNeeded)
        bytes.asShortBuffer().get(dest, destOffset, n)
        return n
    }

    fun readEndingAt(sample: Long, out: ShortArray) {
        val end = sample.coerceIn(0L, sampleCount)
        val count = minOf(out.size.toLong(), end).toInt()
        val offset = out.size - count
        if (bytes.capacity() < count * 2) {
            bytes = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        }
        input.seek(44 + (end - count) * 2)
        input.readFully(bytes.array(), 0, count * 2)
        out.fill(0, toIndex = offset)
        bytes.asShortBuffer().get(out, offset, count)
    }

    override fun close() = input.close()
}
