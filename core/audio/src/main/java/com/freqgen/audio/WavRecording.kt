package com.freqgen.audio

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal class WavRecording(private val destination: File) {
    private val temporary = destination.resolveSibling("${destination.name}.partial")
    private val bytes = ByteArray(8192)
    private var output: RandomAccessFile? = null
    private var writtenBytes = 0L

    fun append(samples: ShortArray, offset: Int, count: Int, sampleRate: Int) {
        val file = output ?: openFile(sampleRate)
        val byteCount = count * 2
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
        try {
            val file = output ?: return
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
            temporary.delete()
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
