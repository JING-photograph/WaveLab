package com.freqgen.app

import android.util.AtomicFile
import com.freqgen.dsp.RenderPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID

internal data class SignalPreset(val id: String, val name: String, val plan: RenderPlan)
internal class PresetNameConflict : IllegalArgumentException()

internal class SignalPresetRepository(directory: File) {
    private val file = AtomicFile(File(directory, "signal_presets.json"))
    private val lock = Mutex()

    suspend fun list(): List<SignalPreset> = withContext(Dispatchers.IO) {
        lock.withLock { read() }
    }

    suspend fun createPreset(name: String, plan: RenderPlan): List<SignalPreset> =
        update { presets ->
            val title = validateName(name, presets)
            presets + SignalPreset(UUID.randomUUID().toString(), title, plan)
        }

    suspend fun renamePreset(id: String, name: String): List<SignalPreset> =
        update { presets ->
            check(presets.any { it.id == id })
            val title = validateName(name, presets.filterNot { it.id == id })
            presets.map { if (it.id == id) it.copy(name = title) else it }
        }

    suspend fun deletePreset(id: String): List<SignalPreset> =
        update { presets -> presets.filterNot { it.id == id } }

    private suspend fun update(change: (List<SignalPreset>) -> List<SignalPreset>): List<SignalPreset> =
        withContext(Dispatchers.IO) {
            lock.withLock { change(read()).also(::write) }
        }

    private fun read(): List<SignalPreset> {
        val bytes = try {
            file.readFully()
        } catch (ex: FileNotFoundException) {
            if (file.baseFile.exists()) throw ex
            return emptyList()
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        check(root.getInt("schemaVersion") == 1)
        val items = root.getJSONArray("presets")
        return List(items.length()) { index ->
            val item = items.getJSONObject(index)
            SignalPreset(
                id = item.getString("id"),
                name = item.getString("name"),
                plan = RenderPlanJson.decode(item.getJSONObject("plan")),
            )
        }
    }

    private fun write(presets: List<SignalPreset>) {
        val items = JSONArray()
        presets.forEach { preset ->
            items.put(
                JSONObject().put("id", preset.id).put("name", preset.name)
                    .put("plan", RenderPlanJson.encode(preset.plan)),
            )
        }
        val bytes = JSONObject().put("schemaVersion", 1).put("presets", items)
            .toString().toByteArray(Charsets.UTF_8)
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (ex: Exception) {
            file.failWrite(output)
            throw ex
        }
    }

    private fun validateName(name: String, existing: List<SignalPreset>): String {
        val title = name.trim()
        require(title.length in 1..PRESET_NAME_LIMIT)
        if (existing.any { it.name.equals(title, ignoreCase = true) }) throw PresetNameConflict()
        return title
    }
}

internal const val PRESET_NAME_LIMIT = 60
