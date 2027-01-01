package com.freqgen.wav

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class WavRecording(private val destination: File) {
    private val temporary = destination.resolveSibling("${destination.name}.partial")
    private var bytes = ByteArray(8192)
    private var output: RandomAccessFile? = null
    private var finished = false
    private var rate: Int? = null
    private var writtenBytes = 0L

    fun append(samples: ShortArray, offset: Int, count: Int, sampleRate: Int) {
        check(!finished)
        require(sampleRate == 44100 || sampleRate == 48000)
        require(rate == null || rate == sampleRate)
        require(offset >= 0 && count in 0..(samples.size - offset) && count <= Int.MAX_VALUE / 2)
        if (count == 0) return
        rate = sampleRate
        val byteCount = count * 2
        if (bytes.size < byteCount) bytes = ByteArray(byteCount)
        val file = output ?: openFile(sampleRate)
        if (36 + writtenBytes + byteCount > 0xffff_ffffL) {
            throw IOException("录音已达到 WAV 文件大小上限")
        }
        repeat(count) { index ->
            val value = samples[offset + index].toInt()
            bytes[index * 2] = value.toByte()
            bytes[index * 2 + 1] = (value shr 8).toByte()
        }
        file.write(bytes, 0, byteCount)
        writtenBytes += byteCount
    }

    private fun openFile(sampleRate: Int): RandomAccessFile {
        Files.createDirectories(destination.absoluteFile.parentFile!!.toPath())
        return RandomAccessFile(temporary, "rw").also {
            output = it
            it.setLength(0)
            writeHeader(it, sampleRate)
        }
    }

    fun finish(keep: Boolean) {
        if (finished) return
        finished = true
        val file = output ?: return
        try {
            val hasAudio = keep && writtenBytes > 0
            file.use {
                if (hasAudio) {
                    it.setLength(44 + writtenBytes)
                    it.seek(4)
                    it.writeInt(Integer.reverseBytes((36 + writtenBytes).toInt()))
                    it.seek(40)
                    it.writeInt(Integer.reverseBytes(writtenBytes.toInt()))
                }
            }
            if (hasAudio) {
                Files.move(
                    temporary.toPath(), destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
                )
            }
        } finally {
            if (!keep || writtenBytes == 0L) temporary.delete()
        }
    }

    companion object {
        /** Only recover our own unfinished PCM recordings, under the capture lock. */
        fun recover(destination: File) {
            val partial = destination.resolveSibling("${destination.name}.partial")
            if (destination.exists()) throw IOException("同名录音已存在")
            if (!partial.isFile) throw IOException("没有可恢复的录音")
            RandomAccessFile(partial, "rw").use { file ->
                readHeader(file, unfinished = true)
                val size = (file.length() - 44) and -2L
                if (size !in 2L..(0xffff_ffffL - 36)) throw IOException("录音数据长度无效")
                file.setLength(44 + size)
                file.seek(4)
                file.writeInt(Integer.reverseBytes((36 + size).toInt()))
                file.seek(40)
                file.writeInt(Integer.reverseBytes(size.toInt()))
            }
            Files.move(partial.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
        }
    }

    private fun writeHeader(file: RandomAccessFile, sampleRate: Int) {
        file.writeBytes("RIFF")
        file.writeInt(Integer.reverseBytes(36))
        file.writeBytes("WAVEfmt ")
        file.writeInt(Integer.reverseBytes(16))
        file.writeShort(0x0100) // PCM
        file.writeShort(0x0100) // Mono
        file.writeInt(Integer.reverseBytes(sampleRate))
        file.writeInt(Integer.reverseBytes(sampleRate * 2))
        file.writeShort(0x0200) // Bytes per frame
        file.writeShort(0x1000) // Bits per sample
        file.writeBytes("data")
        file.writeInt(0)
    }
}
