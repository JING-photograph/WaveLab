package com.freqgen.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.freqgen.dsp.Channel
import com.freqgen.dsp.RenderPlan
import com.freqgen.dsp.Route
import com.freqgen.dsp.Wave
import com.freqgen.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface PresetEdit {
    data class Create(val plan: RenderPlan) : PresetEdit
    data class Rename(val preset: SignalPreset) : PresetEdit
    data class Delete(val preset: SignalPreset) : PresetEdit
}

@Composable
internal fun SignalPresetsSheet(
    layout: AppLayout,
    repository: SignalPresetRepository,
    currentPlan: () -> RenderPlan,
    canLoad: Boolean,
    onDismiss: () -> Unit,
    onLoad: (SignalPreset) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var presets by remember { mutableStateOf<List<SignalPreset>?>(null) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<PresetEdit?>(null) }
    var managed by remember { mutableStateOf<SignalPreset?>(null) }
    var name by remember { mutableStateOf("") }

    suspend fun operation(failure: String, action: suspend () -> Unit) {
        busy = true
        error = null
        try {
            action()
        } catch (ex: CancellationException) {
            throw ex
        } catch (_: PresetNameConflict) {
            error = "已存在同名预设"
        } catch (_: Exception) {
            error = failure
        } finally {
            busy = false
        }
    }

    suspend fun reload() = operation("无法读取预设") { presets = repository.list() }

    LaunchedEffect(repository) { reload() }

    val current = managed
    WaveSheet(
        title = if (current == null) "信号预设" else "管理预设",
        onDismiss = {
            if (!busy) {
                if (current == null) onDismiss() else managed = null
            }
        },
        layout = layout,
    ) {
        if (current != null) {
            WaveSectionTitle(current.name)
            WaveCard {
                WaveNavigationRow(label = "重命名", enabled = !busy) {
                    name = current.name
                    editing = PresetEdit.Rename(current)
                }
                WaveDivider()
                WaveNavigationRow(label = "删除", enabled = !busy) {
                    editing = PresetEdit.Delete(current)
                }
            }
        } else {
            WaveButton(
                onClick = {
                    error = null
                    name = ""
                    editing = PresetEdit.Create(currentPlan())
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && presets != null,
            ) { Text("保存当前配置") }
            if (!canLoad) Text("停止输出后可加载", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (editing == null) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (presets == null && !busy) {
                WaveTextButton({ scope.launch { reload() } }) { Text("重试") }
            }
            presets?.let { items ->
                if (items.isEmpty()) {
                    Text("还没有预设", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    WaveCard {
                        items.forEachIndexed { index, preset ->
                            key(preset.id) {
                                PresetRow(
                                    preset = preset,
                                    canLoad = canLoad && !busy,
                                    canEdit = !busy,
                                    onClick = { if (!onLoad(preset)) error = "停止输出后可加载" },
                                    onManage = {
                                        error = null
                                        managed = preset
                                    },
                                )
                                if (index != items.lastIndex) WaveDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { edit ->
        val deleting = edit is PresetEdit.Delete
        val close = { if (!busy) { editing = null; error = null } }
        WaveDialog(
            onDismissRequest = close,
            title = {
                Text(when (edit) {
                    is PresetEdit.Create -> "保存预设"
                    is PresetEdit.Rename -> "重命名预设"
                    is PresetEdit.Delete -> "删除预设？"
                })
            },
            text = {
                if (edit is PresetEdit.Delete) {
                    Text(error ?: "「${edit.preset.name}」将从预设列表中移除。")
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("预设名称") },
                        singleLine = true,
                        enabled = !busy,
                        isError = error != null || name.trim().length > PRESET_NAME_LIMIT,
                        supportingText = { Text(error ?: "最多 $PRESET_NAME_LIMIT 个字符") },
                        shape = AppShapes.input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                WaveTextButton(
                    onClick = {
                        val title = name.trim()
                        scope.launch {
                            operation(if (deleting) "无法删除预设" else "无法保存预设") {
                                presets = when (edit) {
                                    is PresetEdit.Create -> repository.createPreset(title, edit.plan)
                                    is PresetEdit.Rename -> repository.renamePreset(edit.preset.id, title)
                                    is PresetEdit.Delete -> repository.deletePreset(edit.preset.id)
                                }
                                editing = null
                                managed = null
                            }
                        }
                    },
                    enabled = !busy && (deleting || name.trim().length in 1..PRESET_NAME_LIMIT),
                ) { Text(if (deleting) "删除" else "保存") }
            },
            dismissButton = { WaveTextButton(close, enabled = !busy) { Text("取消") } },
        )
    }
}

@Composable
private fun PresetRow(
    preset: SignalPreset,
    canLoad: Boolean,
    canEdit: Boolean,
    onClick: () -> Unit,
    onManage: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            WaveNavigationRow(
                label = preset.name,
                supportingContent = {
                    Text(
                        preset.plan.summary(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                enabled = canLoad,
                showChevron = false,
                onClick = onClick,
            )
        }
        WaveIconButton(label = "管理预设 ${preset.name}", onClick = onManage, enabled = canEdit) {
            MoreGlyph()
        }
    }
}

private fun RenderPlan.summary(): String =
    if (route == Route.INDEPENDENT) {
        "左 ${left.summary()} · 右 ${right.summary()}"
    } else {
        "${left.summary()} · ${routeNames[route.ordinal]}"
    }

private fun Channel.summary(): String = when {
    noise -> "${waveNames[wave.ordinal]} · ${formatDb(db)}"
    wave == Wave.SWEEP -> "${formatFreq(sweep.start)} → ${formatFreq(sweep.end)} · ${formatDb(db)}"
    else -> "${formatFreq(hz)} ${waveNames[wave.ordinal]} · ${formatDb(db)}"
}
