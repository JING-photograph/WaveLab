package com.freqgen.app

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.freqgen.audio.MicrophoneCapture
import com.freqgen.ui.AppLayout
import com.freqgen.ui.BackArrowGlyph
import com.freqgen.ui.DeleteGlyph
import com.freqgen.ui.EditGlyph
import com.freqgen.ui.ExportGlyph
import com.freqgen.ui.PlayGlyph
import com.freqgen.ui.WaveCard
import com.freqgen.ui.WaveActionSheet
import com.freqgen.ui.AppShapes
import com.freqgen.ui.WaveIconButton
import com.freqgen.ui.WavePage
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun newRecordingFile(privateDir: File): File =
    privateDir.resolve("recordings/WaveLab-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}.wav")

private const val recordingNameLimit = 40
private const val invalidRecordingNameCharacters = "\\/:*?\"<>|"

@Composable
internal fun RecordingsScreen(layout: AppLayout, onBack: () -> Unit, onPreview: (File, String) -> Unit) {
    val context = LocalContext.current
    val privateDir = remember(context) { context.noBackupFilesDir }
    val folder = remember(privateDir) { privateDir.resolve("recordings") }
    val legacy = remember(privateDir) { privateDir.resolve("latest-microphone.wav") }
    val namePreferences = remember(context) { context.getSharedPreferences("recording_names", 0) }
    val names = remember(namePreferences) {
        mutableStateMapOf<String, String>().apply {
            namePreferences.all.forEach { (id, name) ->
                if (name is String) put(id, name)
            }
        }
    }
    val scope = rememberCoroutineScope()
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var recordings by remember { mutableStateOf<List<File>?>(null) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    var exportName by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<File?>(null) }
    var renaming by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf(TextFieldValue()) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(folder) {
        MicrophoneCapture.removeInterruptedRecordings(folder)
        recordings = withContext(Dispatchers.IO) {
            val files = folder.listFiles()?.filter { it.isFile && it.extension == "wav" }.orEmpty()
            (files + listOfNotNull(legacy.takeIf { it.isFile })).sortedByDescending(File::lastModified)
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val name = exportName
        if (uri == null || name == null) {
            exportName = null
        } else {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val source = if (name == legacy.name) legacy else folder.resolve(name)
                        source.inputStream().use { input ->
                            val output = context.contentResolver.openOutputStream(uri, "wt")
                                ?: throw IOException("无法打开导出文件")
                            output.use { input.copyTo(it) }
                        }
                    }
                    notice = "已导出 WAV"
                } catch (_: IOException) {
                    notice = "导出失败，可重试"
                } catch (_: SecurityException) {
                    notice = "无法写入所选位置"
                } finally {
                    exportName = null
                }
            }
        }
    }

    WavePage("录音列表", layout, navigation = { WaveIconButton("返回", onBack) { BackArrowGlyph() } }) { headerHeight ->
        val margin = layout.pageHorizontalPadding(maxWidth)
        LazyColumn(
            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = layout.pageMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = margin, end = margin, top = headerHeight, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
        ) {
            notice?.let { item { Text(it, style = MaterialTheme.typography.bodyMedium) } }
            val files = recordings
            if (files.isNullOrEmpty()) {
                item { WaveCard { Text(if (files == null) "正在读取录音" else "暂无录音") } }
            }
            items(files.orEmpty(), key = { it.name }) { file ->
                val chosen = selectedName == file.name
                val displayName = names[file.name] ?: file.nameWithoutExtension
                WaveCard(onClick = {
                    selectedName = if (chosen) null else file.name
                    notice = null
                }) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(displayName, fontWeight = FontWeight.SemiBold)
                        Text(dateFormat.format(Date(file.lastModified())), style = MaterialTheme.typography.bodySmall)
                    }
                    if (chosen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            WaveIconButton("预览", tonal = true, onClick = { onPreview(file, displayName) }) { PlayGlyph() }
                            WaveIconButton("重命名", enabled = exportName == null, tonal = true, onClick = {
                                renaming = file
                                renameText = TextFieldValue(displayName, TextRange(0, displayName.length))
                            }) { EditGlyph() }
                            WaveIconButton("导出", enabled = exportName == null, tonal = true, onClick = {
                                notice = null
                                exportName = file.name
                                try {
                                    val name = when {
                                        names.containsKey(file.name) -> "$displayName.wav"
                                        file == legacy -> "WaveLab-${file.lastModified()}.wav"
                                        else -> file.name
                                    }
                                    exporter.launch(name)
                                } catch (_: ActivityNotFoundException) {
                                    exportName = null
                                    notice = "找不到系统文件选择器"
                                }
                            }) { ExportGlyph() }
                            WaveIconButton("删除", enabled = exportName == null, tonal = true, onClick = { deleting = file }) {
                                DeleteGlyph()
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { file ->
        val input = renameText.text.trim()
        val name = if (input.endsWith(".wav", ignoreCase = true)) input.dropLast(4).trimEnd() else input
        val hasInvalidCharacters = name.any { it in invalidRecordingNameCharacters || it.isISOControl() } || name.endsWith('.')
        WaveActionSheet(
            onDismissRequest = { renaming = null },
            title = "重命名录音",
            confirmLabel = "保存",
            confirmEnabled = name.isNotEmpty() && !hasInvalidCharacters,
            onConfirm = {
                namePreferences.edit().putString(file.name, name).apply()
                names[file.name] = name
                renaming = null
            },
        ) {
            OutlinedTextField(
                value = renameText,
                onValueChange = { if (it.text.length <= recordingNameLimit) renameText = it },
                label = { Text("录音名称") },
                singleLine = true,
                isError = hasInvalidCharacters,
                supportingText = {
                    Text(if (hasInvalidCharacters) "名称含有文件名不支持的字符" else "${input.length}/$recordingNameLimit")
                },
                shape = AppShapes.input,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    deleting?.let { file ->
        WaveActionSheet(
            onDismissRequest = { deleting = null },
            title = "删除录音？",
            confirmLabel = "删除",
            onConfirm = {
                deleting = null
                selectedName = null
                scope.launch {
                    val deleted = withContext(Dispatchers.IO) { file.delete() || !file.exists() }
                    if (deleted) {
                        recordings = recordings?.filterNot { it == file }
                        names.remove(file.name)
                        namePreferences.edit().remove(file.name).apply()
                    }
                    notice = if (deleted) "已删除录音" else "删除失败，可重试"
                }
            },
        ) {
            Text("将删除应用内这段录音。")
        }
    }
}
