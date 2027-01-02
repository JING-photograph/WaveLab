package com.freqgen.app

import android.content.Context
import android.net.Uri
import com.freqgen.audio.MicrophoneCapture
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class RecordingRepository(private val context: Context) {
    private val folder = context.noBackupFilesDir.resolve("recordings")
    private val legacy = context.noBackupFilesDir.resolve("latest-microphone.wav")
    private val names = context.getSharedPreferences("recording_names", 0)

    private val levels = context.getSharedPreferences("recording_meter_v1", 0)

    fun meterOffset(file: File): Double? =
        levels.getString(file.name, null)?.toDoubleOrNull()?.takeIf { it.isFinite() }

    data class Entry(val file: File, val title: String, val modified: Long, val exportName: String)
    data class Library(val entries: List<Entry>, val unrecovered: Int)

    fun newFile(offset: Double?): File =
        folder.resolve("WaveLab-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}.wav").also { file ->
            if (offset != null) levels.edit().putString(file.name, offset.toString()).apply()
        }

    suspend fun load(): Library = withContext(Dispatchers.IO) {
        val failed = MicrophoneCapture.recoverInterruptedRecordings(folder)
        val files = folder.listFiles()?.filter { it.isFile && it.extension == "wav" }.orEmpty()
        val entries = (files + listOfNotNull(legacy.takeIf { it.isFile })).map { file ->
            val title = names.getString(file.name, null)
            val modified = file.lastModified()
            val export = when {
                title != null -> "$title.wav"
                file == legacy -> "WaveLab-$modified.wav"
                else -> file.name
            }
            Entry(file, title ?: file.nameWithoutExtension, modified, export)
        }
        Library(entries.sortedByDescending { it.modified }, failed)
    }

    fun rename(file: File, title: String) {
        names.edit().putString(file.name, title).apply()
    }

    suspend fun delete(file: File): Boolean = withContext(Dispatchers.IO) {
        val deleted = file.delete() || !file.exists()
        if (deleted) {
            names.edit().remove(file.name).apply()
            levels.edit().remove(file.name).apply()
        }
        deleted
    }

    suspend fun export(name: String, uri: Uri) = withContext(Dispatchers.IO) {
        if (File(name).name != name || !name.endsWith(".wav")) throw IOException("录音名称无效")
        val source = if (name == legacy.name) legacy else folder.resolve(name)
        source.inputStream().use { input ->
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("无法打开导出文件")
            output.use { input.copyTo(it) }
        }
    }
}
